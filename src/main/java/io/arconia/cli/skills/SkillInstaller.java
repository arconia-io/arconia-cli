package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.util.Assert;

import land.oras.ContainerRef;
import land.oras.Layer;
import land.oras.Manifest;
import land.oras.Registry;
import land.oras.utils.ArchiveUtils;
import land.oras.utils.SupportedCompression;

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

    /**
     * Default skills directory path relative to the project root.
     */
    public static final String DEFAULT_SKILLS_PATH = ".agents/skills";

    private final Registry registry;

    /**
     * Creates a new installer using the given registry client.
     *
     * @param registry the ORAS registry client
     */
    public SkillInstaller(Registry registry) {
        Assert.notNull(registry, "registry cannot be null");
        this.registry = registry;
    }

    /**
     * Result of a successful skill installation.
     *
     * @param ref the skill reference with resolved digest
     * @param skillName the installed skill name
     * @param installPath the path where the skill was extracted
     */
    public record InstallResult(
        SkillRef ref,
        String skillName,
        Path installPath
    ) {
        public InstallResult {
            Assert.notNull(ref, "ref cannot be null");
            Assert.hasText(skillName, "skillName cannot be empty");
            Assert.notNull(installPath, "installPath cannot be null");
        }
    }

    /**
     * Installs a skill from an OCI artifact into the project's default skills directory.
     *
     * @param skillRef the OCI reference for the skill artifact
     * @param projectRoot the project root directory
     * @return the result of the installation
     * @throws IOException if the artifact cannot be pulled or extracted
     */
    public InstallResult install(SkillRef skillRef, Path projectRoot) throws IOException {
        return install(skillRef, projectRoot, List.of());
    }

    /**
     * Installs a skill from an OCI artifact into the project.
     * <p>
     * The skill is always extracted to the default {@code .agents/skills} directory.
     * If additional base paths are specified, a per-skill symbolic link is created in each
     * vendor directory pointing back to the primary install location. The OCI artifact is
     * only fetched once.
     *
     * @param skillRef the OCI reference for the skill artifact
     * @param projectRoot the project root directory
     * @param additionalBasePaths extra base directories to copy the skill into (e.g. {@code .claude/skills})
     * @return the result of the installation
     * @throws IOException if the artifact cannot be pulled or extracted
     */
    public InstallResult install(SkillRef skillRef, Path projectRoot, List<String> additionalBasePaths) throws IOException {
        return install(skillRef, projectRoot, additionalBasePaths, true);
    }

    /**
     * Installs a skill declared in {@code skills.json}, as {@code arconia skills install} does.
     * <p>
     * If the lock file records the same source and version, exactly the locked content is installed,
     * even if the version tag points to something else by now. Otherwise the declared version is
     * resolved and locked. The manifest is the input here: it is never modified.
     *
     * @param entry the skill declared in the manifest
     * @param projectRoot the project root directory
     * @return the result of the installation
     * @throws IOException if the artifact cannot be pulled or extracted
     */
    public InstallResult installDeclared(SkillsManifest.SkillEntry entry, Path projectRoot) throws IOException {
        Assert.notNull(entry, "entry cannot be null");
        Assert.notNull(projectRoot, "projectRoot cannot be null");

        SkillRef skillRef = SkillRef.parse(entry.version() != null ? "%s:%s".formatted(entry.source(), entry.version()) : entry.source());

        SkillsLockfile.LockfileEntry locked = SkillsLockfile.load(projectRoot).findEntry(skillRef.skillName());
        if (locked != null
                && locked.source().registry().equals(skillRef.registry())
                && locked.source().repository().equals(skillRef.repository())
                && locked.source().tag().equals(skillRef.effectiveTag())) {
            skillRef = skillRef.mutate().tag(skillRef.effectiveTag()).digest(locked.source().digest()).build();
        }

        List<String> additionalBasePaths = entry.additionalBasePaths() != null ? entry.additionalBasePaths() : List.of();
        return install(skillRef, projectRoot, additionalBasePaths, false);
    }

    private InstallResult install(SkillRef skillRef, Path projectRoot, List<String> additionalBasePaths,
                                  boolean declareInManifest) throws IOException {
        Assert.notNull(skillRef, "skillRef cannot be null");
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        Assert.notNull(additionalBasePaths, "additionalBasePaths cannot be null");

        // 1. Resolve the manifest to get the digest
        ContainerRef containerRef = skillRef.toContainerRef();
        Manifest manifest = registry.getManifest(containerRef);
        String digest = manifest.getDigest();
        SkillRef resolvedRef = skillRef.mutate().digest(digest).build();

        // 2. Use the repository slug as the skill name (last segment of the OCI ref path).
        //    It becomes a directory name, so it must be a valid skill name.
        String skillName = skillRef.skillName();
        SkillConfig.validateName(skillName);

        // 3. Prepare the primary installation directory
        Path skillsDir = projectRoot.resolve(DEFAULT_SKILLS_PATH);
        Path installPath = skillsDir.resolve(skillName);

        // 4. Check the additional vendor directories before changing anything
        List<Path> vendorInstallPaths = new ArrayList<>();
        for (String basePath : additionalBasePaths) {
            Path vendorInstallPath = projectRoot.resolve(basePath).resolve(skillName).normalize();
            validateInsideProjectRoot(vendorInstallPath, projectRoot, basePath);
            validateReplaceable(vendorInstallPath, skillName, projectRoot);
            vendorInstallPaths.add(vendorInstallPath);
        }

        validateArtifactType(manifest, skillRef);
        Layer contentLayer = findContentLayer(manifest, skillRef);

        // 5. Download and extract the content into a project-local temp directory,
        //    check it is the expected skill, and only then put it in place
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

        // 6. Create symlinks in additional vendor directories
        List<String> resolvedAdditionalPaths = new ArrayList<>();
        for (Path vendorInstallPath : vendorInstallPaths) {
            // A copy made by a previous installation (where symlinks are not available) is replaced.
            if (Files.isDirectory(vendorInstallPath, LinkOption.NOFOLLOW_LINKS)) {
                IoUtils.deleteSkillLink(vendorInstallPath, skillName);
            }
            IoUtils.createSkillSymlink(vendorInstallPath, installPath);
            resolvedAdditionalPaths.add(projectRoot.relativize(vendorInstallPath).toString());
        }

        // 7. Declare the skill in skills.json, unless it is installed from it
        if (declareInManifest) {
            updateManifest(skillRef, skillName, additionalBasePaths, projectRoot);
        }

        // 8. Update skills.lock.json
        updateLockfile(resolvedRef, skillName, installPath, resolvedAdditionalPaths, projectRoot);

        return new InstallResult(resolvedRef, skillName, installPath);
    }

    /**
     * Validates that the resolved path is inside the project root.
     * Prevents path traversal via malicious {@code additionalBasePaths} in {@code skills.json}.
     *
     * @param resolvedPath the resolved absolute path to validate
     * @param projectRoot the project root directory
     * @param basePath the original base path (for error messages)
     */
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
    private static void validateReplaceable(Path vendorInstallPath, String skillName, Path projectRoot) throws IOException {
        if (!Files.exists(vendorInstallPath, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(vendorInstallPath)) {
            return;
        }

        String relativePath = projectRoot.toAbsolutePath().normalize()
                .relativize(vendorInstallPath.toAbsolutePath().normalize()).toString();
        SkillsLockfile.LockfileEntry lockEntry = SkillsLockfile.load(projectRoot).findEntry(skillName);
        boolean installedBefore = lockEntry != null && lockEntry.additionalPaths() != null
                && lockEntry.additionalPaths().contains(relativePath);

        if (!installedBefore || !Files.isDirectory(vendorInstallPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException(
                "'%s' already exists and was not created by the Arconia CLI. Move or delete it, then try again."
                    .formatted(relativePath));
        }
    }

    /**
     * Updates the {@code skills.json} manifest file with the newly installed skill.
     */
    private void updateManifest(SkillRef ref, String skillName, List<String> additionalBasePaths,
                                Path projectRoot) throws IOException {
        SkillsManifest manifest = SkillsManifest.load(projectRoot);

        var entryBuilder = SkillsManifest.SkillEntry.builder()
            .name(skillName)
            .source("%s/%s".formatted(ref.registry(), ref.repository()))
            .version(ref.effectiveTag());

        if (!additionalBasePaths.isEmpty()) {
            entryBuilder.additionalBasePaths(additionalBasePaths);
        }

        // The file is written only when something changed, so that its formatting is left alone otherwise.
        SkillsManifest.SkillEntry entry = entryBuilder.build();
        if (!entry.equals(manifest.findSkill(skillName))) {
            manifest.addSkill(entry).save(projectRoot);
        }
    }

    /**
     * Updates the {@code skills.lock.json} lock file with the exact resolved reference.
     */
    private void updateLockfile(SkillRef resolvedRef, String skillName, Path installPath,
                                List<String> additionalPaths, Path projectRoot) throws IOException {
        SkillsLockfile lockfile = SkillsLockfile.load(projectRoot);

        var source = SkillsLockfile.Source.builder()
            .registry(resolvedRef.registry())
            .repository(resolvedRef.repository())
            .tag(resolvedRef.effectiveTag())
            .digest(resolvedRef.digest())
            .ref(resolvedRef.fullReference())
            .build();

        String relativePath = projectRoot.relativize(installPath).toString();

        var entryBuilder = SkillsLockfile.LockfileEntry.builder()
            .name(skillName)
            .path(relativePath)
            .source(source)
            .installedAt(Instant.now().toString());

        if (!additionalPaths.isEmpty()) {
            entryBuilder.additionalPaths(additionalPaths);
        }

        lockfile = lockfile.addOrUpdateEntry(entryBuilder.build());
        lockfile.save(projectRoot);
    }

}
