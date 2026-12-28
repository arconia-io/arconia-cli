package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.core.CliException;
import io.arconia.cli.project.catalog.service.ProjectCatalogRegistry.CatalogEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCatalogRegistry}.
 */
class ProjectCatalogRegistryTests {

    private static final Instant FETCHED_AT = Instant.parse("2026-01-01T10:00:00Z");

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        System.setProperty("arconia.config.home", tempDir.toString());
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("arconia.config.home");
    }

    @Test
    void registryIsStoredInTheProjectsConfigurationDirectory() {
        assertThat(ProjectCatalogRegistry.registryPath()).isEqualTo(tempDir.resolve("projects").resolve("catalogs.json"));
    }

    @Test
    void loadReturnsEmptyRegistryWhenNothingIsRegistered() throws IOException {
        ProjectCatalogRegistry registry = ProjectCatalogRegistry.load();

        assertThat(registry.catalogs()).isEmpty();
        assertThat(registry.builtInCatalogDismissed()).isFalse();
        assertThat(ProjectCatalogRegistry.registryPath()).doesNotExist();
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")), true);

        registry.save();

        assertThat(ProjectCatalogRegistry.load()).isEqualTo(registry);
        assertThat(Files.readString(ProjectCatalogRegistry.registryPath())).endsWith("\n");
    }

    @Test
    void loadToleratesMissingAndUnknownFields() throws IOException {
        Files.createDirectories(ProjectCatalogRegistry.registryPath().getParent());
        Files.writeString(ProjectCatalogRegistry.registryPath(), """
                { "somethingNew": true }
                """);

        ProjectCatalogRegistry registry = ProjectCatalogRegistry.load();

        assertThat(registry.catalogs()).isEmpty();
        assertThat(registry.builtInCatalogDismissed()).isFalse();
    }

    @Test
    void loadFailsClearlyWhenTheFileIsNotValid() throws IOException {
        Files.createDirectories(ProjectCatalogRegistry.registryPath().getParent());
        Files.writeString(ProjectCatalogRegistry.registryPath(), "{ not json");

        assertThatThrownBy(ProjectCatalogRegistry::load)
                .isInstanceOf(CliException.class)
                .hasMessageContaining("catalogs.json");
    }

    @Test
    void findReturnsTheCatalogWithThatName() {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")), false);

        assertThat(registry.find("two")).isEqualTo(entry("two", "sha256:2"));
        assertThat(registry.find("three")).isNull();
    }

    @Test
    void withAddsANewCatalogAtTheEnd() {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1")), false);

        assertThat(registry.with(entry("two", "sha256:2")).catalogs())
                .containsExactly(entry("one", "sha256:1"), entry("two", "sha256:2"));
        assertThat(registry.catalogs()).hasSize(1);
    }

    @Test
    void withReplacesTheCatalogOfTheSameNameInPlace() {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")), true);

        ProjectCatalogRegistry updated = registry.with(entry("one", "sha256:new"));

        assertThat(updated.catalogs()).containsExactly(entry("one", "sha256:new"), entry("two", "sha256:2"));
        assertThat(updated.builtInCatalogDismissed()).isTrue();
    }

    @Test
    void withoutRemovesTheCatalogOfThatName() {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")), false);

        assertThat(registry.without("one").catalogs()).containsExactly(entry("two", "sha256:2"));
        assertThat(registry.without("three")).isEqualTo(registry);
    }

    @Test
    void withBuiltInCatalogDismissedKeepsTheCatalogs() {
        var registry = new ProjectCatalogRegistry(List.of(entry("one", "sha256:1")), false);

        assertThat(registry.withBuiltInCatalogDismissed(true))
                .isEqualTo(new ProjectCatalogRegistry(List.of(entry("one", "sha256:1")), true));
    }

    @Test
    void catalogEntryRequiresEveryField() {
        assertThatThrownBy(() -> new CatalogEntry("", "ref", "sha256:1", FETCHED_AT)).hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new CatalogEntry("one", " ", "sha256:1", FETCHED_AT)).hasMessageContaining("ref cannot be null or empty");
        assertThatThrownBy(() -> new CatalogEntry("one", "ref", null, FETCHED_AT)).hasMessageContaining("digest cannot be null or empty");
        assertThatThrownBy(() -> new CatalogEntry("one", "ref", "sha256:1", null)).hasMessageContaining("lastFetchedAt cannot be null");
    }

    private static CatalogEntry entry(String name, String digest) {
        return new CatalogEntry(name, "ghcr.io/acme/catalogs/" + name + ":1.0.0", digest, FETCHED_AT);
    }

}
