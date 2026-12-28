package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillCollectionCache}.
 */
class SkillCollectionCacheTests {

    @TempDir
    Path tempDir;

    private static final SkillCollection COLLECTION = new SkillCollection("acme", "1.0.0", "The Acme skills", List.of(
            new SkillCollection.Skill("pull-request", "1.2.0", "Creates pull requests", "ghcr.io/org/skills/pull-request:1.2.0", "sha256:1")));

    @BeforeEach
    void setUp() {
        System.setProperty("arconia.cache.home", tempDir.toString());
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("arconia.cache.home");
    }

    @Test
    void cacheFileIsInTheSkillsCacheDirectory() {
        assertThat(SkillCollectionCache.cacheFile("acme")).isEqualTo(tempDir.resolve("skills").resolve("acme.json"));
    }

    @Test
    void cacheFileRejectsNamesThatAreNotSimple() {
        assertThatThrownBy(() -> SkillCollectionCache.cacheFile("../acme")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SkillCollectionCache.cacheFile(" ")).hasMessageContaining("collectionName cannot be null or empty");
    }

    @Test
    void loadReturnsNullWhenThereIsNoLocalCopy() throws IOException {
        assertThat(SkillCollectionCache.load("acme")).isNull();
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        SkillCollectionCache.save("acme", COLLECTION);

        assertThat(SkillCollectionCache.load("acme")).isEqualTo(COLLECTION);
        assertThat(Files.readString(SkillCollectionCache.cacheFile("acme"))).doesNotContain("installRef").endsWith("\n");
    }

    @Test
    void loadReadsTheFormatOfEarlierVersions() throws IOException {
        Files.createDirectories(SkillCollectionCache.cacheFile("acme").getParent());
        Files.writeString(SkillCollectionCache.cacheFile("acme"), """
                {
                  "collectionName" : "acme",
                  "collectionVersion" : "1.0.0",
                  "description" : "The Acme skills",
                  "skills" : [ {
                    "name" : "pull-request",
                    "version" : "1.2.0",
                    "description" : "Creates pull requests",
                    "ref" : "ghcr.io/org/skills/pull-request:1.2.0",
                    "digest" : "sha256:1"
                  } ]
                }
                """);

        assertThat(SkillCollectionCache.load("acme")).isEqualTo(COLLECTION);
    }

    @Test
    void deleteRemovesTheLocalCopy() throws IOException {
        SkillCollectionCache.save("acme", COLLECTION);

        SkillCollectionCache.delete("acme");
        SkillCollectionCache.delete("acme");

        assertThat(SkillCollectionCache.load("acme")).isNull();
    }

}
