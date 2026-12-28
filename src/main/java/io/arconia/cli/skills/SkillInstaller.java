package io.arconia.cli.skills;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import land.oras.ContainerRef;
import land.oras.Layer;
import land.oras.Manifest;
import land.oras.Registry;
import land.oras.utils.ArchiveUtils;
import land.oras.utils.SupportedCompression;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.utils.IoUtils;

/**
 * Installs agent skills from OCI artifacts into a project's skills directory.
 * <p>
 * Implements the installation workflow defined in the Agent Skills OCI Artifact Specification:
 * <ol>
 *   <li>Resolves the OCI reference to a manifest digest</li>
 *   <li>Pulls the skill artifact content layer</li>
 *   <li>Extracts the tar.gz archive to the skills directory</li>
 *   <li>Updates {@code skills.json} and {@code skills.lock.json}</li>
 * </ol>
 */
public final class SkillInstaller {

    public static final String DEFAULT_SKILLS_PATH = ".agents/skills";

    private final Registry registry;
    private final CliConsole console;

    public SkillInstaller(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Installs a skill in the project and declares it in the manifest: what {@code skills add}
     * and {@code skills update} do.
     *
     * @param additionalBasePaths the directories of other agent vendors to link the skill from
     * @throws CliException if a skill with the same name is installed from somewhere else
     */
    public SkillsLockfile.LockfileEntry install(SkillsProject project, SkillRef skillRef, List<String> additionalBasePaths) throws IOException {
        Assert.notNull(project, "project cannot be null");
        Assert.notNull(skillRef, "skillRef cannot be null");
        Assert.notNull(additionalBasePaths, "additionalBasePaths cannot be null");

        String skillName = skillRef.skillName();
        SkillsLockfile.LockfileEntry installed = project.lockfile().find(skillName);
        SkillsManifest.SkillEntry declared = project.manifest().find(skillName);
        String otherSource = installed != null && !installed.source().repositoryRef().equals(skillRef.source()) ? installed.source().repositoryRef()
                : declared != null && !declared.source().equals(skillRef.source()) ? declared.source()
                : null;
        if (otherSource != null) {
            throw new CliException("A skill named '%s' is already installed from %s. Remove it first with 'arconia skills remove --name %s'."
                    .formatted(skillName, otherSource, skillName));
        }

        SkillsLockfile.LockfileEntry entry = installFiles(project, skillRef, additionalBasePaths);
        project.declare(new SkillsManifest.SkillEntry(skillName, skillRef.source(), skillRef.effectiveTag(), additionalBasePaths));
        project.save();
        return entry;
    }

    /**
     * Installs a skill the manifest declares, without changing the manifest: what {@code skills install} does.
     * <p>
     * When the lockfile records the same source and version, the locked digest is installed,
     * so that everyone working on the project gets the same content. Otherwise the declared
     * version is resolved and the lockfile is updated.
     */
    public SkillsLockfile.LockfileEntry installDeclared(SkillsProject project, SkillsManifest.SkillEntry declared) throws IOException {
        Assert.notNull(project, "project cannot be null");
        Assert.notNull(declared, "declared cannot be null");

        SkillRef skillRef = declared.toRef();
        SkillsLockfile.LockfileEntry locked = project.lockfile().find(skillRef.skillName());
        if (locked != null
                && locked.source().repositoryRef().equals(skillRef.source())
                && locked.source().tag().equals(skillRef.effectiveTag())) {
            skillRef = skillRef.withTag(skillRef.effectiveTag()).withDigest(locked.source().digest());
        }

        List<String> additionalBasePaths = declared.additionalBasePaths() != null ? declared.additionalBasePaths() : List.of();
        SkillsLockfile.LockfileEntry entry = installFiles(project, skillRef, additionalBasePaths);
        project.save();
        return entry;
    }

    /**
     * Deletes the files of an installed skill and removes it from the manifest and the lockfile.
     * A path that does not look like an installed skill is left in place.
     *
     * @return the paths that were left in place
     */
    public static List<String> uninstall(SkillsProject project, SkillsLockfile.LockfileEntry entry, CliConsole console) throws IOException {
        Assert.notNull(project, "project cannot be null");
        Assert.notNull(entry, "entry cannot be null");
        Assert.notNull(console, "console cannot be null");

        List<String> leftInPlace = new ArrayList<>();
        Path projectRoot = project.root();
        for (String relativePath : entry.allPaths()) {
            Path path = projectRoot.resolve(relativePath).normalize();
            try {
                if (!path.startsWith(projectRoot) || path.equals(projectRoot)) {
                    throw new IllegalArgumentException("Refusing to delete '%s': it is not inside the project.".formatted(relativePath));
                }
                if (relativePath.equals(entry.path())) {
                    if (Files.exists(path)) {
                        IoUtils.deleteSkillDirectory(path, projectRoot, DEFAULT_SKILLS_PATH);
                    }
                }
                else {
                    IoUtils.deleteSkillLink(path, entry.name());
                }
                console.verbose("Deleted: %s".formatted(path));
            }
            catch (IllegalArgumentException ex) {
                console.warn(ex.getMessage());
                leftInPlace.add(relativePath);
            }
        }

        project.remove(entry.name());
        project.save();
        return leftInPlace;
    }

    private SkillsLockfile.LockfileEntry installFiles(SkillsProject project, SkillRef skillRef, List<String> additionalBasePaths) throws IOException {
        Path projectRoot = project.root();
        String skillName = skillRef.skillName();

        console.info("Installing skill: %s".formatted(skillRef.fullTagReference()));

        ContainerRef containerRef = skillRef.toContainerRef();
        Manifest manifest = registry.getManifest(containerRef);
        SkillRef resolvedRef = skillRef.withDigest(manifest.getDigest());

        Path skillsDir = projectRoot.resolve(DEFAULT_SKILLS_PATH);
        Path installPath = skillsDir.resolve(skillName);

        // Check everything before changing anything in the project.
        SkillsLockfile.LockfileEntry installed = project.lockfile().find(skillName);
        List<Path> vendorInstallPaths = new ArrayList<>();
        for (String basePath : additionalBasePaths) {
            Path vendorInstallPath = projectRoot.resolve(basePath).resolve(skillName).normalize();
            validateInsideProjectRoot(vendorInstallPath, projectRoot, basePath);
            validateReplaceable(vendorInstallPath, installed, projectRoot);
            vendorInstallPaths.add(vendorInstallPath);
        }
        validateArtifactType(manifest, skillRef);
        Layer contentLayer = findContentLayer(manifest, skillRef);

        // Extract next to the target, check the content, then swap it in.
        Path tempDir = IoUtils.createTempDirectory(projectRoot);
        try {
            Path archive = tempDir.resolve("content.tar.gz");
            registry.fetchBlob(containerRef.withDigest(contentLayer.getDigest()), archive);
            Path extractionDir = Files.createDirectory(tempDir.resolve("content"));
            ArchiveUtils.uncompressuntar(archive, extractionDir, SupportedCompression.GZIP.getMediaType());
            Path extractedSkill = findExtractedSkill(extractionDir, skillName, skillRef);

            Files.createDirectories(skillsDir);
            replaceSkillDirectory(extractedSkill, installPath, tempDir.resolve("previous"));
        }
        finally {
            IoUtils.deleteTempDirectory(tempDir);
        }

        List<String> additionalPaths = new ArrayList<>();
        for (Path vendorInstallPath : vendorInstallPaths) {
            if (Files.isDirectory(vendorInstallPath, LinkOption.NOFOLLOW_LINKS)) {
                IoUtils.deleteSkillLink(vendorInstallPath, skillName);
            }
            IoUtils.createSkillSymlink(vendorInstallPath, installPath);
            additionalPaths.add(relativePath(projectRoot, vendorInstallPath));
        }

        // The lockfile is left as it is when the same artifact is already installed in the same places.
        SkillsLockfile.Source source = SkillsLockfile.Source.of(resolvedRef);
        String path = relativePath(projectRoot, installPath);
        boolean unchanged = installed != null
                && installed.source().digest().equals(source.digest())
                && installed.source().tag().equals(source.tag())
                && installed.source().repositoryRef().equals(source.repositoryRef())
                && installed.allPaths().equals(Stream.concat(Stream.of(path), additionalPaths.stream()).toList());
        SkillsLockfile.LockfileEntry entry = unchanged ? installed
                : new SkillsLockfile.LockfileEntry(skillName, path, additionalPaths, source, Instant.now().toString());
        if (!unchanged) {
            project.lock(entry);
        }

        console.info("Installed skill '%s' in %s".formatted(skillName, path));
        if (!additionalPaths.isEmpty()) {
            console.info("  Also linked from: %s".formatted(String.join(", ", additionalPaths)));
        }
        console.verbose("Digest: %s".formatted(source.digest()));
        return entry;
    }

    /**
     * Returns a path relative to the project, with {@code /} on every platform: it is written to files that are shared.
     */
    private static String relativePath(Path projectRoot, Path path) {
        return projectRoot.relativize(path.toAbsolutePath().normalize()).toString().replace(File.separatorChar, '/');
    }

    private static void validateInsideProjectRoot(Path resolvedPath, Path projectRoot, String basePath) {
        Path normalizedResolved = resolvedPath.toAbsolutePath().normalize();
        Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
        if (!normalizedResolved.startsWith(normalizedRoot)) {
            throw new IllegalArgumentException(
                "Refusing to create skill entry at '%s': additionalBasePath '%s' resolves outside the project root '%s'"
                    .formatted(normalizedResolved, basePath, normalizedRoot));
        }
    }

    /**
     * Checks that the artifact is an agent skill, so that other kinds of artifacts
     * (e.g. project templates or container images) are never unpacked as skills.
     */
    private static void validateArtifactType(Manifest manifest, SkillRef skillRef) throws IOException {
        String artifactType = manifest.getArtifactTypeAsString();
        if (!SkillMediaTypes.SKILL_ARTIFACT_TYPE.equals(artifactType)) {
            throw new IOException("'%s' is not an agent skill (artifact type: %s).".formatted(
                skillRef.fullTagReference(), artifactType != null ? artifactType : "none"));
        }
    }

    private static Layer findContentLayer(Manifest manifest, SkillRef skillRef) throws IOException {
        return manifest.getLayers().stream()
            .filter(layer -> SkillMediaTypes.SKILL_CONTENT_LAYER.equals(layer.getMediaType()))
            .findFirst()
            .orElseThrow(() -> new IOException("'%s' has no skill content layer (%s).".formatted(
                skillRef.fullTagReference(), SkillMediaTypes.SKILL_CONTENT_LAYER)));
    }

    /**
     * Finds the skill directory in the extracted archive content.
     * <p>
     * The archive must contain exactly one top-level entry: a directory named after the skill
     * that contains a {@code SKILL.md} file. Anything else is rejected, so that an archive
     * can never add or overwrite files belonging to other skills.
     */
    private static Path findExtractedSkill(Path extractionDir, String skillName, SkillRef skillRef) throws IOException {
        List<Path> entries;
        try (Stream<Path> stream = Files.list(extractionDir)) {
            entries = stream.toList();
        }

        if (entries.size() != 1) {
            throw new IOException("'%s' must contain exactly one skill directory, but contains %d top-level entries."
                .formatted(skillRef.fullTagReference(), entries.size()));
        }

        Path extractedSkill = entries.getFirst();
        String extractedName = extractedSkill.getFileName().toString();
        if (!Files.isDirectory(extractedSkill, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("'%s' does not contain a skill directory.".formatted(skillRef.fullTagReference()));
        }
        if (!extractedName.equals(skillName)) {
            throw new IOException("'%s' contains the skill '%s', which does not match the name '%s' in its reference."
                .formatted(skillRef.fullTagReference(), extractedName, skillName));
        }
        if (!Files.isRegularFile(extractedSkill.resolve(SkillFrontmatterParser.SKILL_FILENAME), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("'%s' does not contain a %s file.".formatted(
                skillRef.fullTagReference(), SkillFrontmatterParser.SKILL_FILENAME));
        }
        return extractedSkill;
    }

    /**
     * Puts the new skill directory in place, replacing a previous installation of the same skill.
     * <p>
     * The previous installation is set aside first and restored if the new one cannot be put
     * in place, so that the project is never left without the skill or with a mix of both versions.
     *
     * @param newSkill the directory holding the new content of the skill
     * @param installPath where the skill is installed
     * @param backupPath where to set the previous installation aside (deleted by the caller)
     */
    private static void replaceSkillDirectory(Path newSkill, Path installPath, Path backupPath) throws IOException {
        boolean previousExists = Files.exists(installPath, LinkOption.NOFOLLOW_LINKS);
        if (previousExists) {
            boolean isSkillDirectory = Files.isDirectory(installPath, LinkOption.NOFOLLOW_LINKS)
                    && Files.isRegularFile(installPath.resolve(SkillFrontmatterParser.SKILL_FILENAME), LinkOption.NOFOLLOW_LINKS);
            if (!isSkillDirectory) {
                throw new IOException("'%s' already exists and is not a skill directory. Move or delete it, then try again."
                    .formatted(installPath));
            }
            Files.move(installPath, backupPath);
        }

        try {
            Files.move(newSkill, installPath);
        }
        catch (IOException ex) {
            if (previousExists) {
                Files.move(backupPath, installPath);
            }
            throw ex;
        }
    }

    /**
     * Checks that linking the skill at the given location would not destroy the user's own content.
     * <p>
     * A symbolic link can always be replaced. A directory can be replaced only if a previous
     * installation of the same skill created it, as recorded in the lock file (this happens on
     * systems where symbolic links are not available).
     *
     * @throws IOException if a file or directory not managed by the installer exists at the location
     */
    private static void validateReplaceable(Path vendorInstallPath, SkillsLockfile.@Nullable LockfileEntry installed, Path projectRoot) throws IOException {
        if (!Files.exists(vendorInstallPath, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(vendorInstallPath)) {
            return;
        }

        String relativePath = relativePath(projectRoot, vendorInstallPath);
        boolean installedBefore = installed != null && installed.additionalPaths() != null
                && installed.additionalPaths().contains(relativePath);
        if (!installedBefore || !Files.isDirectory(vendorInstallPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException(
                "'%s' already exists and was not created by the Arconia CLI. Move or delete it, then try again."
                    .formatted(relativePath));
        }
    }

    /**
     * Updates the {@code skills.json} manifest file with the newly installed skill.
     */

}
