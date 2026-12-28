package io.arconia.cli.skills;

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
import io.arconia.cli.skills.SkillCollectionRegistry.CollectionEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillCollectionRegistry}.
 */
class SkillCollectionRegistryTests {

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
    void registryIsStoredInTheSkillsConfigurationDirectory() {
        assertThat(SkillCollectionRegistry.registryPath()).isEqualTo(tempDir.resolve("skills").resolve("collections.json"));
    }

    @Test
    void loadReturnsEmptyRegistryWhenNothingIsRegistered() throws IOException {
        assertThat(SkillCollectionRegistry.load().collections()).isEmpty();
        assertThat(SkillCollectionRegistry.registryPath()).doesNotExist();
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        var registry = new SkillCollectionRegistry(List.of(entry("one", "sha256:1"), new CollectionEntry("two", "ghcr.io/acme/two", null, null)));

        registry.save();

        assertThat(SkillCollectionRegistry.load()).isEqualTo(registry);
        assertThat(Files.readString(SkillCollectionRegistry.registryPath())).endsWith("\n");
    }

    @Test
    void loadReadsTheFormatOfEarlierVersions() throws IOException {
        Files.createDirectories(SkillCollectionRegistry.registryPath().getParent());
        Files.writeString(SkillCollectionRegistry.registryPath(), """
                {
                  "collections" : [ {
                    "name" : "one",
                    "ref" : "ghcr.io/acme/collections/one:1.0.0",
                    "digest" : "sha256:1",
                    "lastFetchedAt" : "2026-01-01T10:00:00Z"
                  } ],
                  "somethingNew" : true
                }
                """);

        assertThat(SkillCollectionRegistry.load().collections()).containsExactly(entry("one", "sha256:1"));
    }

    @Test
    void loadFailsClearlyWhenTheFileIsNotValid() throws IOException {
        Files.createDirectories(SkillCollectionRegistry.registryPath().getParent());
        Files.writeString(SkillCollectionRegistry.registryPath(), "{ not json");

        assertThatThrownBy(SkillCollectionRegistry::load)
                .isInstanceOf(CliException.class)
                .hasMessageContaining("collections.json");
    }

    @Test
    void findReturnsTheCollectionWithThatName() {
        var registry = new SkillCollectionRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")));

        assertThat(registry.find("two")).isEqualTo(entry("two", "sha256:2"));
        assertThat(registry.find("three")).isNull();
    }

    @Test
    void withAddsANewCollectionAtTheEnd() {
        var registry = new SkillCollectionRegistry(List.of(entry("one", "sha256:1")));

        assertThat(registry.with(entry("two", "sha256:2")).collections()).containsExactly(entry("one", "sha256:1"), entry("two", "sha256:2"));
        assertThat(registry.collections()).hasSize(1);
    }

    @Test
    void withReplacesTheCollectionOfTheSameNameInPlace() {
        var registry = new SkillCollectionRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")));

        assertThat(registry.with(entry("one", "sha256:new")).collections()).containsExactly(entry("one", "sha256:new"), entry("two", "sha256:2"));
    }

    @Test
    void withoutRemovesTheCollectionOfThatName() {
        var registry = new SkillCollectionRegistry(List.of(entry("one", "sha256:1"), entry("two", "sha256:2")));

        assertThat(registry.without("one").collections()).containsExactly(entry("two", "sha256:2"));
        assertThat(registry.without("three")).isEqualTo(registry);
    }

    @Test
    void collectionEntryRequiresNameAndRef() {
        assertThatThrownBy(() -> new CollectionEntry("", "ref", null, null)).hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new CollectionEntry("one", " ", null, null)).hasMessageContaining("ref cannot be null or empty");
    }

    private static CollectionEntry entry(String name, String digest) {
        return new CollectionEntry(name, "ghcr.io/acme/collections/" + name + ":1.0.0", digest, FETCHED_AT);
    }

}
