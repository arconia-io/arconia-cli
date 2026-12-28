package io.arconia.cli.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import land.oras.ContainerRef;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.catalog.ProjectCatalogPublisher;
import io.arconia.cli.project.catalog.ProjectCatalogPushArguments;
import io.arconia.cli.project.catalog.service.ProjectCatalogRegistry;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link ProjectCreator}, with templates whose Gradle wrapper is a script recording its arguments.
 */
@DisabledOnOs(OS.WINDOWS)
class ProjectCreatorIT extends OciIntegrationTests {

    @TempDir
    Path tempDir;

    private Path templateDir;
    private Path targetDir;
    private Registry registry;
    private String repository;
    private TestConsole console;

    @BeforeEach
    void setUp() throws IOException {
        System.setProperty("arconia.config.home", tempDir.resolve("config").toString());
        System.setProperty("arconia.cache.home", tempDir.resolve("cache").toString());
        // Keep the tests away from the built-in catalog, which is fetched from the network.
        ProjectCatalogRegistry.load().withBuiltInCatalogDismissed(true).save();

        String registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder().withRegistry(registryUrl).withInsecure(true).withSkipTlsVerify(true).build();
        repository = "%s/test/creator".formatted(registryUrl);
        console = new TestConsole();

        targetDir = Files.createDirectory(tempDir.resolve("target"));
        templateDir = Files.createDirectory(tempDir.resolve("demo-template"));
        Files.writeString(templateDir.resolve("README.md"), "first version");
        Files.writeString(templateDir.resolve(ProjectConfigParser.CONFIG_FILE_NAME), """
                schemaVersion: "1"
                name: demo-template
                description: A demo template
                packageName: com.example.template
                """);
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("arconia.config.home");
        System.clearProperty("arconia.cache.home");
    }

    @Test
    void createFromCatalogDownloadsTheRecordedArtifactAndCustomizesIt() throws IOException {
        addFakeGradleWrapper();
        ContainerRef templateRef = ContainerRef.parse(repository).withTag("demo-1.0.0");
        ProjectTemplate template = new ProjectPublisher(registry, console).publish(templateDir, templateRef, Map.of(), null).artifacts().getFirst();
        ContainerRef catalogRef = ContainerRef.parse(repository).withTag("catalog-1.0.0");
        new ProjectCatalogPublisher(registry, console).publish(new ProjectCatalogPushArguments(
                catalogRef, "demo", "A demo catalog", Map.of(), null, List.of(template.ref()), null));
        new ProjectCatalogService(registry, console).addCatalog("demo", catalogRef.toString());

        // The tag is published again after the catalog recorded the template.
        Files.writeString(templateDir.resolve("README.md"), "second version");
        new ProjectPublisher(registry, console).publish(templateDir, templateRef, Map.of(), null);

        new ProjectCreator(registry, console).create(ProjectCreateArguments.of("my-app", "My \"app\"", "io.acme", null), "demo-template", targetDir);

        Path project = targetDir.resolve("my-app");
        assertThat(project.resolve("README.md")).hasContent("first version");
        assertThat(project.resolve(ProjectConfigParser.CONFIG_FILE_NAME)).doesNotExist();
        assertThat(Files.readString(project.resolve("calls.txt")))
                .contains("rewriteRun")
                .contains("-DactiveRecipe=io.arconia.rewrite.CustomizeProjectTemplate");
    }

    @Test
    void createFromFullReferenceUsesThatReference() throws IOException {
        addFakeGradleWrapper();
        ContainerRef templateRef = ContainerRef.parse(repository).withTag("direct-1.0.0");
        new ProjectPublisher(registry, console).publish(templateDir, templateRef, Map.of(), null);

        new ProjectCreator(registry, console).create(ProjectCreateArguments.of("direct-app", null, "io.acme", null), templateRef.toString(), targetDir);

        assertThat(targetDir.resolve("direct-app").resolve("README.md")).hasContent("first version");
    }

    @Test
    void createRemovesTheProjectWhenCustomizationFails() throws IOException {
        // Without a build tool the customization cannot run.
        ContainerRef templateRef = ContainerRef.parse(repository).withTag("no-build-1.0.0");
        new ProjectPublisher(registry, console).publish(templateDir, templateRef, Map.of(), null);

        assertThatThrownBy(() -> new ProjectCreator(registry, console)
                .create(ProjectCreateArguments.of("broken-app", null, "io.acme", null), templateRef.toString(), targetDir))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Cannot detect the build tool");

        assertThat(targetDir).isEmptyDirectory();
    }

    private void addFakeGradleWrapper() throws IOException {
        Files.createFile(templateDir.resolve("settings.gradle"));
        Path wrapper = templateDir.resolve("gradlew");
        Files.writeString(wrapper, """
                #!/bin/sh
                echo "$@" >> "$(dirname "$0")/calls.txt"
                """);
        Files.setPosixFilePermissions(wrapper, PosixFilePermissions.fromString("rwxr-xr-x"));
    }

}
