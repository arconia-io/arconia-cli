package io.arconia.cli.skills;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import land.oras.Index;
import land.oras.ManifestDescriptor;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactMediaTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillCollection}.
 */
class SkillCollectionTests {

    @Test
    void fromIndexReadsTheCollectionAndItsSkills() {
        Index index = Index.fromManifests(List.of(
                descriptor("sha256:1", Map.of(
                        SkillAnnotations.SKILL_NAME, "pull-request",
                        ArtifactAnnotations.OCI_VERSION, "1.2.0",
                        ArtifactAnnotations.OCI_DESCRIPTION, "Creates pull requests",
                        SkillAnnotations.SKILL_REF, "ghcr.io/org/skills/pull-request:1.2.0")),
                descriptor("sha256:2", Map.of(ArtifactAnnotations.OCI_TITLE, "review"))))
                .withAnnotations(Map.of(
                        SkillAnnotations.COLLECTION_NAME, "acme",
                        ArtifactAnnotations.OCI_VERSION, "3.0.0",
                        ArtifactAnnotations.OCI_DESCRIPTION, "The Acme skills"));

        SkillCollection collection = SkillCollection.fromIndex(index, "fallback");

        assertThat(collection.collectionName()).isEqualTo("acme");
        assertThat(collection.collectionVersion()).isEqualTo("3.0.0");
        assertThat(collection.description()).isEqualTo("The Acme skills");
        assertThat(collection.skills()).containsExactly(
                new SkillCollection.Skill("pull-request", "1.2.0", "Creates pull requests", "ghcr.io/org/skills/pull-request:1.2.0", "sha256:1"),
                new SkillCollection.Skill("review", null, null, null, "sha256:2"));
    }

    @Test
    void fromIndexUsesTheFallbackNameAndSkipsEntriesWithoutName() {
        Index index = Index.fromManifests(List.of(descriptor("sha256:1", Map.of(ArtifactAnnotations.OCI_VERSION, "1.0.0"))));

        SkillCollection collection = SkillCollection.fromIndex(index, "fallback");

        assertThat(collection.collectionName()).isEqualTo("fallback");
        assertThat(collection.skills()).isEmpty();
    }

    @Test
    void findReturnsTheSkillWithThatName() {
        var skill = new SkillCollection.Skill("pull-request", "1.0.0", null, null, null);
        var collection = new SkillCollection("acme", null, null, List.of(skill));

        assertThat(collection.find("pull-request")).isEqualTo(skill);
        assertThat(collection.find("other")).isNull();
    }

    @Test
    void installRefAddsTheRecordedDigestToTheReference() {
        assertThat(new SkillCollection.Skill("pr", "1.0.0", null, "localhost:5000/skills/pr:1.0.0", "sha256:1").installRef())
                .isEqualTo("localhost:5000/skills/pr:1.0.0@sha256:1");
        assertThat(new SkillCollection.Skill("pr", null, null, "ghcr.io/org/skills/pr", "sha256:1").installRef())
                .isEqualTo("ghcr.io/org/skills/pr:latest@sha256:1");
        assertThat(new SkillCollection.Skill("pr", null, null, "ghcr.io/org/skills/pr:1.0.0", null).installRef())
                .isEqualTo("ghcr.io/org/skills/pr:1.0.0");
        assertThat(new SkillCollection.Skill("pr", null, null, null, "sha256:1").installRef()).isNull();
    }

    @Test
    void namesAreRequired() {
        assertThatThrownBy(() -> new SkillCollection("", null, null, List.of())).hasMessageContaining("collectionName cannot be null or empty");
        assertThatThrownBy(() -> new SkillCollection.Skill(" ", null, null, null, null)).hasMessageContaining("name cannot be null or empty");
    }

    private static ManifestDescriptor descriptor(String digest, Map<String, String> annotations) {
        return ManifestDescriptor.of(ArtifactMediaTypes.IMAGE_MANIFEST, digest, 10).withAnnotations(annotations);
    }

}
