package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.Annotations;
import land.oras.ArtifactType;
import land.oras.ContainerRef;
import land.oras.Manifest;
import land.oras.Registry;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactConfigParser;
import io.arconia.cli.artifact.ArtifactInfo;
import io.arconia.cli.artifact.ArtifactPublisher;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;
import io.arconia.cli.utils.DateTimeUtils;
import io.arconia.cli.utils.GitUtils;
import io.arconia.cli.utils.IoUtils;
import io.arconia.cli.utils.SemverUtils;

/**
 * Publishes agent skills as OCI artifacts, following the Agent Skills OCI Artifacts Specification.
 * <p>
 * A skill is a directory with a {@code SKILL.md} file, named after the skill. It is published to a repository
 * whose last segment is the skill name, under a semantic version tag.
 */
public final class SkillPublisher {

    private final Registry registry;
    private final CliConsole console;

    public SkillPublisher(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Publishes the skill in the given directory.
     *
     * @param skillDirectory the skill directory, containing {@code SKILL.md}
     * @param ref the reference to publish to, including the semantic version tag
     * @param additionalTags further tags for the same artifact (e.g. {@code latest})
     * @param annotations additional annotations for the artifact
     * @param reportPath where to write the publish report, if wanted
     * @throws IllegalArgumentException if the directory is not a valid skill or does not match the reference
     */
    public ArtifactPublishReport publish(Path skillDirectory, ContainerRef ref, List<String> additionalTags,
            Map<String, String> annotations, @Nullable Path reportPath) throws IOException {
        Assert.notNull(skillDirectory, "skillDirectory cannot be null");
        Assert.notNull(ref, "ref cannot be null");
        Assert.notNull(additionalTags, "additionalTags cannot be null");
        Assert.notNull(annotations, "annotations cannot be null");

        Skill skill = read(skillDirectory, ref);
        return report(List.of(push(skill, additionalTags, annotations)), reportPath);
    }

    /**
     * Publishes every skill found in the direct subdirectories of the given directory,
     * each to {@code <baseRef>/<skill name>:<tag>}.
     * <p>
     * Every skill is checked before any is published. If a skill cannot be published,
     * the report still lists the ones published before it.
     */
    public ArtifactPublishReport publishAll(Path parentPath, String baseRef, String tag, List<String> additionalTags,
            Map<String, String> annotations, @Nullable Path reportPath) throws IOException {
        Assert.notNull(parentPath, "parentPath cannot be null");
        Assert.hasText(baseRef, "baseRef cannot be null or empty");
        Assert.hasText(tag, "tag cannot be null or empty");
        Assert.notNull(additionalTags, "additionalTags cannot be null");
        Assert.notNull(annotations, "annotations cannot be null");

        if (!Files.isDirectory(parentPath)) {
            throw new IllegalArgumentException("Path is not a directory: %s".formatted(parentPath));
        }
        List<Skill> skills = new ArrayList<>();
        for (Path skillDirectory : IoUtils.discoverSubDirectoriesWithFile(parentPath, SkillFrontmatterParser.SKILL_FILENAME)) {
            String directoryName = skillDirectory.getFileName().toString();
            skills.add(read(skillDirectory, ContainerRef.parse("%s/%s".formatted(baseRef, directoryName)).withTag(tag)));
        }
        if (skills.isEmpty()) {
            throw new CliException("No skill found in the subdirectories of %s (a skill has a %s file)."
                    .formatted(parentPath, SkillFrontmatterParser.SKILL_FILENAME));
        }

        console.info("Found %d skill(s) in %s".formatted(skills.size(), parentPath));

        List<ArtifactEntry> published = new ArrayList<>();
        try {
            for (Skill skill : skills) {
                console.newLine();
                published.add(push(skill, additionalTags, annotations));
            }
        }
        finally {
            if (published.size() < skills.size()) {
                console.warn("Published %d of %d skills.".formatted(published.size(), skills.size()));
            }
            console.newLine();
            report(published, reportPath);
        }
        return ArtifactPublishReport.of(published);
    }

    private record Skill(Path directory, SkillConfig config, ContainerRef ref) {}

    private static Skill read(Path skillDirectory, ContainerRef ref) throws IOException {
        if (!Files.isDirectory(skillDirectory)) {
            throw new IllegalArgumentException("Skill path is not a directory: %s".formatted(skillDirectory));
        }
        if (!Files.exists(skillDirectory.resolve(SkillFrontmatterParser.SKILL_FILENAME))) {
            throw new IllegalArgumentException("%s not found in directory: %s".formatted(SkillFrontmatterParser.SKILL_FILENAME, skillDirectory));
        }
        String version = ref.getTag();
        if (!StringUtils.hasText(version) || !SemverUtils.isSemver(version)) {
            throw new IllegalArgumentException(
                    "Tag '%s' is not a valid semver version (e.g. 1.2.0). Use --additional-tag for other tags like 'latest'.".formatted(version));
        }

        SkillConfig config = SkillConfig.fromFrontmatter(SkillFrontmatterParser.parseFromDirectory(skillDirectory), version);

        // A skill is installed in a directory named after the last segment of its reference:
        // the directory, the name in SKILL.md and that segment must be the same.
        String directoryName = skillDirectory.toAbsolutePath().normalize().getFileName().toString();
        if (!directoryName.equals(config.name())) {
            throw new IllegalArgumentException(
                    "Skill directory name '%s' does not match skill name '%s' declared in %s. Rename the directory to match."
                            .formatted(directoryName, config.name(), SkillFrontmatterParser.SKILL_FILENAME));
        }
        String repository = ref.getFullRepository();
        String repositoryName = repository.substring(repository.lastIndexOf('/') + 1);
        if (!repositoryName.equals(config.name())) {
            throw new IllegalArgumentException(
                    "The reference '%s/%s' must end with the skill name '%s'.".formatted(ref.getRegistry(), repository, config.name()));
        }
        return new Skill(skillDirectory, config, ref);
    }

    private ArtifactEntry push(Skill skill, List<String> additionalTags, Map<String, String> annotations) throws IOException {
        SkillConfig config = skill.config();
        console.info("Publishing skill '%s'...".formatted(config.name()));

        Manifest manifest = new ArtifactPublisher(registry).publish(ArtifactInfo.builder()
                .config(ArtifactConfigParser.fromObject(config, SkillMediaTypes.SKILL_CONFIG))
                .annotations(Annotations.ofManifest(buildAnnotations(config, skill.directory(), annotations)))
                .path(skill.directory())
                .containerRef(skill.ref())
                .artifactType(ArtifactType.from(SkillMediaTypes.SKILL_ARTIFACT_TYPE))
                .contentType(SkillMediaTypes.SKILL_CONTENT_LAYER)
                .build());

        console.info("Published skill '%s'".formatted(config.name()));
        console.info("OCI Artifact: %s".formatted(skill.ref()));
        for (String additionalTag : additionalTags) {
            // The same manifest under another tag: no new digest.
            ContainerRef taggedRef = skill.ref().withTag(additionalTag);
            registry.pushManifest(taggedRef, manifest);
            console.info("Tagged: %s".formatted(taggedRef));
        }
        console.info("Digest: %s".formatted(manifest.getDigest()));

        return new ArtifactEntry(config.name(), skill.ref().toString(), skill.ref().getTag(), manifest.getDigest(), config.description());
    }

    private ArtifactPublishReport report(List<ArtifactEntry> published, @Nullable Path reportPath) throws IOException {
        ArtifactPublishReport report = ArtifactPublishReport.of(published);
        if (reportPath != null) {
            report.save(reportPath);
            console.info("Report: %s".formatted(reportPath));
        }
        return report;
    }

    private static Map<String, String> buildAnnotations(SkillConfig config, Path skillDirectory, Map<String, String> extraAnnotations) {
        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(ArtifactAnnotations.OCI_CREATED, DateTimeUtils.nowIso());
        annotations.put(ArtifactAnnotations.OCI_TITLE, config.name());
        putIfPresent(annotations, ArtifactAnnotations.OCI_DESCRIPTION, config.description());
        putIfPresent(annotations, ArtifactAnnotations.OCI_LICENSES, config.license());
        putIfPresent(annotations, ArtifactAnnotations.OCI_VERSION, config.version());
        putIfPresent(annotations, ArtifactAnnotations.OCI_SOURCE, GitUtils.getRemoteUrl(skillDirectory));
        putIfPresent(annotations, ArtifactAnnotations.OCI_REVISION, GitUtils.getRevision(skillDirectory));
        annotations.put(SkillAnnotations.SKILL_NAME, config.name());
        putIfPresent(annotations, SkillAnnotations.SKILL_COMPATIBILITY, config.compatibility());
        // Annotations given by the user take precedence.
        annotations.putAll(extraAnnotations);
        return annotations;
    }

    private static void putIfPresent(Map<String, String> annotations, String key, @Nullable String value) {
        if (StringUtils.hasText(value)) {
            annotations.put(key, value);
        }
    }

}
