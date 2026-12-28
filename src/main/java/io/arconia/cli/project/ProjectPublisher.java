package io.arconia.cli.project;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import land.oras.Annotations;
import land.oras.ArtifactType;
import land.oras.ContainerRef;
import land.oras.Manifest;
import land.oras.Registry;

import io.arconia.cli.artifact.ArtifactInfo;
import io.arconia.cli.artifact.ArtifactPublisher;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.oci.ProjectAnnotations;
import io.arconia.cli.project.oci.ProjectConfig;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.project.oci.ProjectMediaTypes;
import io.arconia.cli.utils.IoUtils;

/**
 * Publishes project templates as OCI artifacts.
 */
public final class ProjectPublisher {

    private final CliConsole console;
    private final Registry registry;

    public ProjectPublisher(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.console = console;
        this.registry = registry;
    }

    /**
     * Publishes the template in the given directory.
     *
     * @param projectPath the template directory, containing {@code project.yml}
     * @param ref the reference to publish to, including the tag
     * @param annotations additional annotations for the artifact
     * @param reportPath where to write the push report, if wanted
     */
    public ProjectPushReport publish(Path projectPath, ContainerRef ref, Map<String, String> annotations, @Nullable Path reportPath) throws IOException {
        Assert.notNull(projectPath, "projectPath cannot be null");
        Assert.notNull(ref, "ref cannot be null");
        Assert.notNull(annotations, "annotations cannot be null");

        ProjectTemplate template = push(projectPath, ProjectConfigParser.parseFromDirectory(projectPath), ref, annotations);
        return report(List.of(template), reportPath);
    }

    /**
     * Publishes every template found in the direct subdirectories of the given directory,
     * each to {@code <baseRef>/<template name>:<tag>}.
     * <p>
     * If a template cannot be published, the report still lists the ones published before it.
     */
    public ProjectPushReport publishAll(Path parentPath, String baseRef, String tag, Map<String, String> annotations, @Nullable Path reportPath) throws IOException {
        Assert.notNull(parentPath, "parentPath cannot be null");
        Assert.hasText(baseRef, "baseRef cannot be null or empty");
        Assert.hasText(tag, "tag cannot be null or empty");
        Assert.notNull(annotations, "annotations cannot be null");

        // Read every template configuration before publishing anything.
        Map<String, Path> projectPaths = new LinkedHashMap<>();
        Map<String, ProjectConfig> projectConfigs = new LinkedHashMap<>();
        for (Path projectPath : IoUtils.discoverSubDirectoriesWithFile(parentPath, ProjectConfigParser.CONFIG_FILE_NAME)) {
            ProjectConfig projectConfig = ProjectConfigParser.parseFromDirectory(projectPath);
            Path other = projectPaths.put(projectConfig.name(), projectPath);
            if (other != null) {
                throw new CliException("Two templates are named '%s': %s and %s".formatted(projectConfig.name(), other, projectPath));
            }
            projectConfigs.put(projectConfig.name(), projectConfig);
        }
        if (projectConfigs.isEmpty()) {
            throw new CliException("No template found in the subdirectories of %s (a template has a %s file)."
                    .formatted(parentPath, ProjectConfigParser.CONFIG_FILE_NAME));
        }

        console.info("Found %d template(s) in %s".formatted(projectConfigs.size(), parentPath));

        List<ProjectTemplate> published = new ArrayList<>();
        try {
            for (ProjectConfig projectConfig : projectConfigs.values()) {
                console.newLine();
                ContainerRef ref = ContainerRef.parse("%s/%s".formatted(baseRef, projectConfig.name())).withTag(tag);
                published.add(push(projectPaths.get(projectConfig.name()), projectConfig, ref, annotations));
            }
        }
        finally {
            if (published.size() < projectConfigs.size()) {
                console.warn("Published %d of %d templates.".formatted(published.size(), projectConfigs.size()));
            }
            console.newLine();
            report(published, reportPath);
        }
        return new ProjectPushReport(published);
    }

    private ProjectTemplate push(Path projectPath, ProjectConfig projectConfig, ContainerRef ref, Map<String, String> annotations) throws IOException {
        console.info("Publishing template '%s'...".formatted(projectConfig.name()));

        Manifest manifest = new ArtifactPublisher(registry).publish(ArtifactInfo.builder()
                .config(projectConfig.toConfig())
                .annotations(Annotations.ofManifest(ProjectAnnotations.computeAnnotations(projectConfig, projectPath, ref.getTag(), annotations)))
                .path(projectPath)
                .containerRef(ref)
                .artifactType(ArtifactType.from(ProjectMediaTypes.PROJECT_ARTIFACT_TYPE))
                .contentType(ProjectMediaTypes.PROJECT_ARTIFACT_CONTENT_LAYER)
                .build());

        console.info("Published template '%s'".formatted(projectConfig.name()));
        console.info("OCI Artifact: %s".formatted(ref));
        console.info("Digest: %s".formatted(manifest.getDigest()));

        return new ProjectTemplate(projectConfig.name(), projectConfig.description(), projectConfig.type(), projectConfig.license(),
                projectConfig.labels(), ref.toString(), ref.getTag(), manifest.getDigest());
    }

    private ProjectPushReport report(List<ProjectTemplate> published, @Nullable Path reportPath) throws IOException {
        ProjectPushReport report = new ProjectPushReport(published);
        if (reportPath != null) {
            report.save(reportPath);
            console.info("Report: %s".formatted(reportPath));
        }
        return report;
    }

}
