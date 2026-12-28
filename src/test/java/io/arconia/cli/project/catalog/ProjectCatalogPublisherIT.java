package io.arconia.cli.project.catalog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.ManifestDescriptor;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.ProjectPublisher;
import io.arconia.cli.project.ProjectPushReport;
import io.arconia.cli.project.ProjectTemplate;
import io.arconia.cli.project.catalog.service.ProjectCatalogCache;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.project.oci.ProjectMediaTypes;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link ProjectCatalogPublisher}.
 */
class ProjectCatalogPublisherIT extends OciIntegrationTests {

    @TempDir
    Path projectDir;

    private ProjectCatalogPublisher publisher;
    private ProjectPublisher projectPublisher;
    private Registry registry;
    private String registryUrl;

    @BeforeEach
    void setUp() throws IOException {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder()
                .withRegistry(registryUrl)
                .withInsecure(true)
                .withSkipTlsVerify(true)
                .build();
        publisher = new ProjectCatalogPublisher(registry, new TestConsole());
        projectPublisher = new ProjectPublisher(registry, new TestConsole());

        Files.writeString(projectDir.resolve("README.md"), "# Test project");
        Files.writeString(projectDir.resolve(ProjectConfigParser.CONFIG_FILE_NAME), """
                schemaVersion: "1"
                name: my-project
                description: A test project
                type: service
                license: Apache-2.0
                labels: [java, spring]
                """);
    }

    @Test
    void publishCatalogFromTemplateReferences() throws IOException {
        String catalogName = "spring-templates";
        ProjectTemplate template = pushProject(catalogName, "project-1.0.0");

        ProjectCatalogPushReport report = publisher.publish(arguments(catalogName, Map.of(), null, List.of(template.ref()), null));

        assertThat(report.artifacts()).singleElement().satisfies(entry -> {
            assertThat(entry.name()).isEqualTo(catalogName);
            assertThat(entry.description()).isEqualTo("A catalog of templates");
            assertThat(entry.tag()).isEqualTo("1.0.0");
            assertThat(entry.digest()).startsWith("sha256:");
            assertThat(entry.ref()).isEqualTo(catalogRef(catalogName) + ":1.0.0");
        });
        assertThat(projectDir.resolve(ProjectCatalogPushReport.DEFAULT_FILENAME)).doesNotExist();
    }

    @Test
    void publishedCatalogRecordsEachTemplateWithItsDigestAndSize() throws IOException {
        String catalogName = "recorded-templates";
        ProjectTemplate template = pushProject(catalogName, "project-1.0.0");

        publisher.publish(arguments(catalogName, Map.of(), saveReport(template), List.of(), null));

        Index index = registry.getIndex(ContainerRef.parse(catalogRef(catalogName) + ":1.0.0"));
        assertThat(index.getArtifactType().getMediaType()).isEqualTo(ProjectMediaTypes.PROJECT_CATALOG_ARTIFACT_TYPE);
        ManifestDescriptor descriptor = index.getManifests().getFirst();
        assertThat(descriptor.getDigest()).isEqualTo(template.digest());
        assertThat(descriptor.getSize()).isPositive();
        assertThat(descriptor.getArtifactType()).isEqualTo(ProjectMediaTypes.PROJECT_ARTIFACT_TYPE);
        assertThat(ProjectCatalogCache.templates(index)).containsExactly(template);
    }

    @Test
    void publishCatalogFromReportUsesTheRecordedDigestEvenIfTheTagMoved() throws IOException {
        String catalogName = "moved-templates";
        ProjectTemplate recorded = pushProject(catalogName, "project-1.0.0");
        Files.writeString(projectDir.resolve("README.md"), "# Changed after the report was written");
        ProjectTemplate moved = pushProject(catalogName, "project-1.0.0");
        assertThat(moved.digest()).isNotEqualTo(recorded.digest());

        publisher.publish(arguments(catalogName, Map.of(), saveReport(recorded), List.of(), null));

        Index index = registry.getIndex(ContainerRef.parse(catalogRef(catalogName) + ":1.0.0"));
        assertThat(index.getManifests()).singleElement()
                .satisfies(descriptor -> assertThat(descriptor.getDigest()).isEqualTo(recorded.digest()));
    }

    @Test
    void publishCatalogMergesReportAndTemplateReferences() throws IOException {
        String catalogName = "merged-templates";
        ProjectTemplate first = pushProject(catalogName, "first-1.0.0");
        renameProject("other-project");
        ProjectTemplate second = pushProject(catalogName, "second-1.0.0");

        publisher.publish(arguments(catalogName, Map.of(), saveReport(first), List.of(first.ref(), second.ref()), null));

        Index index = registry.getIndex(ContainerRef.parse(catalogRef(catalogName) + ":1.0.0"));
        assertThat(index.getManifests()).extracting(ManifestDescriptor::getDigest).containsExactly(first.digest(), second.digest());
    }

    @Test
    void publishCatalogRejectsTwoTemplatesWithTheSameName() throws IOException {
        String catalogName = "duplicate-templates";
        ProjectTemplate first = pushProject(catalogName, "project-1.0.0");
        Files.writeString(projectDir.resolve("README.md"), "# A newer version");
        ProjectTemplate second = pushProject(catalogName, "project-2.0.0");

        assertThatThrownBy(() -> publisher.publish(arguments(catalogName, Map.of(), null, List.of(first.ref(), second.ref()), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Two templates are named 'my-project'");
    }

    @Test
    void publishCatalogIncludesAnnotationsInIndex() throws IOException {
        String catalogName = "annotated-templates";
        ProjectTemplate template = pushProject(catalogName, "project-1.0.0");

        publisher.publish(arguments(catalogName, Map.of("custom.team", "platform"), saveReport(template), List.of(), null));

        Index index = registry.getIndex(ContainerRef.parse(catalogRef(catalogName) + ":1.0.0"));
        assertThat(index.getAnnotations())
                .containsEntry("custom.team", "platform")
                .containsEntry(ArtifactAnnotations.OCI_TITLE, catalogName)
                .containsEntry(ArtifactAnnotations.OCI_VERSION, "1.0.0");
    }

    @Test
    void publishCatalogWritesReportWhenAsked() throws IOException {
        String catalogName = "report-catalog";
        ProjectTemplate template = pushProject(catalogName, "project-1.0.0");
        Path catalogReportFile = projectDir.resolve("catalog-push-report.json");

        ProjectCatalogPushReport report = publisher.publish(arguments(catalogName, Map.of(), saveReport(template), List.of(), catalogReportFile));

        assertThat(ProjectCatalogPushReport.load(catalogReportFile)).isEqualTo(report);
    }

    @Test
    void publishCatalogRejectsAnArtifactThatIsNotATemplate() throws IOException {
        String catalogName = "wrong-templates";
        ProjectTemplate template = pushProject(catalogName, "project-1.0.0");
        publisher.publish(arguments(catalogName, Map.of(), null, List.of(template.ref()), null));

        // The catalog itself is not a template.
        assertThatThrownBy(() -> publisher.publish(arguments("other-" + catalogName, Map.of(), null, List.of(catalogRef(catalogName) + ":1.0.0"), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("is not a project template");
    }

    @Test
    void publishCatalogWithoutTemplatesFails() {
        assertThatThrownBy(() -> publisher.publish(arguments("empty-templates", Map.of(), null, List.of(), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("There is no template to publish");
    }

    private ProjectTemplate pushProject(String catalogName, String tag) throws IOException {
        // Templates go in the repository of the catalog: a registry requires an index to reference manifests of its own repository.
        return projectPublisher.publish(projectDir, ContainerRef.parse(catalogRef(catalogName)).withTag(tag), Map.of(), null)
                .artifacts().getFirst();
    }

    private void renameProject(String name) throws IOException {
        Path configFile = projectDir.resolve(ProjectConfigParser.CONFIG_FILE_NAME);
        Files.writeString(configFile, Files.readString(configFile).replace("name: my-project", "name: " + name));
    }

    private Path saveReport(ProjectTemplate... templates) throws IOException {
        Path reportFile = projectDir.resolve("template-push-report.json");
        new ProjectPushReport(List.of(templates)).save(reportFile);
        return reportFile;
    }

    private String catalogRef(String name) {
        return "%s/test/catalogs/%s".formatted(registryUrl, name);
    }

    private ProjectCatalogPushArguments arguments(String name, Map<String, String> annotations, Path fromReport, List<String> templates, Path reportPath) {
        return new ProjectCatalogPushArguments(ContainerRef.parse(catalogRef(name)).withTag("1.0.0"), name, "A catalog of templates",
                annotations, fromReport, templates, reportPath);
    }

}
