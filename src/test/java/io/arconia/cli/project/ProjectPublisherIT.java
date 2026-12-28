package io.arconia.cli.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.ContainerRef;
import land.oras.Manifest;
import land.oras.Registry;
import land.oras.exception.OrasException;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link ProjectPublisher}.
 */
class ProjectPublisherIT extends OciIntegrationTests {

    @TempDir
    Path tempDir;

    private Path projectDir;
    private ProjectPublisher publisher;
    private Registry registry;
    private String registryUrl;
    private TestConsole console;

    @BeforeEach
    void setUp() throws IOException {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder()
                .withRegistry(registryUrl)
                .withInsecure(true)
                .withSkipTlsVerify(true)
                .build();
        console = new TestConsole();
        publisher = new ProjectPublisher(registry, console);
        projectDir = createTemplate(tempDir, "my-app");
    }

    @Test
    void publishReturnsReportWithMetadata() throws IOException {
        ProjectPushReport report = publisher.publish(projectDir, ref("my-app", "1.0.0"), Map.of(), null);

        assertThat(report.artifacts()).singleElement().satisfies(template -> {
            assertThat(template.name()).isEqualTo("my-app");
            assertThat(template.description()).isEqualTo("Template my-app");
            assertThat(template.type()).isEqualTo("service");
            assertThat(template.license()).isEqualTo("Apache-2.0");
            assertThat(template.tag()).isEqualTo("1.0.0");
            assertThat(template.digest()).startsWith("sha256:");
            assertThat(template.ref()).isEqualTo("%s/test/my-app:1.0.0".formatted(registryUrl));
        });
        assertThat(tempDir.resolve(ProjectPushReport.DEFAULT_FILENAME)).doesNotExist();
    }

    @Test
    void publishIncludesAdditionalAnnotationsInManifest() throws IOException {
        publisher.publish(projectDir, ref("my-app-annotated", "1.0.0"), Map.of("custom.team", "platform"), null);

        Manifest manifest = registry.getManifest(ref("my-app-annotated", "1.0.0"));
        assertThat(manifest.getAnnotations())
                .containsEntry("custom.team", "platform")
                .containsEntry("org.opencontainers.image.version", "1.0.0");
    }

    @Test
    void publishWritesReportWhenAsked() throws IOException {
        Path reportFile = tempDir.resolve("push-report.json");

        ProjectPushReport report = publisher.publish(projectDir, ref("my-app-report", "1.0.0"), Map.of(), reportFile);

        assertThat(ProjectPushReport.load(reportFile)).isEqualTo(report);
    }

    @Test
    void publishAllPublishesEveryTemplateUnderTheBaseReference() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("templates"));
        createTemplate(parent, "alpha");
        createTemplate(parent, "beta");
        Files.createDirectory(parent.resolve("not-a-template"));
        Path reportFile = tempDir.resolve("push-report.json");

        ProjectPushReport report = publisher.publishAll(parent, "%s/test/all".formatted(registryUrl), "2.0.0", Map.of(), reportFile);

        assertThat(report.artifacts()).extracting(ProjectTemplate::ref).containsExactly(
                "%s/test/all/alpha:2.0.0".formatted(registryUrl), "%s/test/all/beta:2.0.0".formatted(registryUrl));
        assertThat(ProjectPushReport.load(reportFile)).isEqualTo(report);
        assertThat(registry.getManifest(ContainerRef.parse(report.artifacts().getFirst().pinnedRef())).getAnnotations())
                .containsEntry("org.opencontainers.image.title", "alpha");
    }

    @Test
    void publishAllChecksEveryConfigurationBeforePublishing() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("templates"));
        createTemplate(parent, "alpha");
        Files.createDirectory(parent.resolve("broken"));
        Files.writeString(parent.resolve("broken").resolve(ProjectConfigParser.CONFIG_FILE_NAME), "name: [not, valid");

        assertThatThrownBy(() -> publisher.publishAll(parent, "%s/test/checked".formatted(registryUrl), "1.0.0", Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Failed to parse project.yml");
        assertThatThrownBy(() -> registry.getManifest(ContainerRef.parse("%s/test/checked/alpha:1.0.0".formatted(registryUrl))))
                .isInstanceOf(OrasException.class);
    }

    @Test
    void publishAllRejectsTwoTemplatesWithTheSameName() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("templates"));
        createTemplate(parent, "alpha");
        Path copy = Files.createDirectory(parent.resolve("alpha-copy"));
        Files.copy(parent.resolve("alpha").resolve(ProjectConfigParser.CONFIG_FILE_NAME), copy.resolve(ProjectConfigParser.CONFIG_FILE_NAME));

        assertThatThrownBy(() -> publisher.publishAll(parent, "%s/test/dup".formatted(registryUrl), "1.0.0", Map.of(), null))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Two templates are named 'alpha'");
    }

    @Test
    void publishAllWritesReportOfWhatWasPublishedWhenATemplateFails() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("templates"));
        createTemplate(parent, "alpha");
        // A name that is not a valid repository name: the registry refuses it.
        createTemplate(parent, "beta");
        Files.writeString(parent.resolve("beta").resolve(ProjectConfigParser.CONFIG_FILE_NAME), """
                schemaVersion: "1"
                name: Not_A_Valid_Repository
                description: Refused by the registry
                """);
        Path reportFile = tempDir.resolve("push-report.json");

        assertThatThrownBy(() -> publisher.publishAll(parent, "%s/test/partial".formatted(registryUrl), "1.0.0", Map.of(), reportFile))
                .isInstanceOf(RuntimeException.class);

        assertThat(ProjectPushReport.load(reportFile).artifacts()).extracting(ProjectTemplate::name).containsExactly("alpha");
        assertThat(console.err()).contains("Published 1 of 2 templates.");
    }

    @Test
    void publishAllFailsWhenThereIsNoTemplate() {
        assertThatThrownBy(() -> publisher.publishAll(projectDir, "%s/test/none".formatted(registryUrl), "1.0.0", Map.of(), null))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("No template found");
    }

    private ContainerRef ref(String name, String tag) {
        return ContainerRef.parse("%s/test/%s".formatted(registryUrl, name)).withTag(tag);
    }

    private static Path createTemplate(Path parent, String name) throws IOException {
        Path directory = Files.createDirectory(parent.resolve(name));
        Files.writeString(directory.resolve("README.md"), "# " + name);
        Files.writeString(directory.resolve(ProjectConfigParser.CONFIG_FILE_NAME), """
                schemaVersion: "1"
                name: %s
                description: Template %s
                type: service
                license: Apache-2.0
                labels: [java, spring]
                """.formatted(name, name));
        return directory;
    }

}
