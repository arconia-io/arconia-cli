package io.arconia.cli.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link OciUtils}.
 */
class OciUtilsTests {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "ghcr.io/org/app:1.2.0, ghcr.io/org/app, 1.2.0",
            "ghcr.io/org/app, ghcr.io/org/app, null",
            "localhost:5000/org/app, localhost:5000/org/app, null",
            "localhost:5000/org/app:latest, localhost:5000/org/app, latest",
            "registry.local:8080/image:v1, registry.local:8080/image, v1",
            "docker.io/library/alpine:3.18, docker.io/library/alpine, 3.18",
            "ubuntu:22.04, ubuntu, 22.04",
            "ubuntu, ubuntu, null",
    })
    void extractRepoBaseAndTag(String ref, String repoBase, String tag) {
        assertThat(OciUtils.extractRepoBase(ref)).isEqualTo(repoBase);
        assertThat(OciUtils.extractTag(ref)).isEqualTo(tag);
    }

    @Test
    void extractRepoBaseWithEmptyStringReturnsEmptyString() {
        assertThat(OciUtils.extractRepoBase("")).isEmpty();
        assertThat(OciUtils.extractTag("")).isNull();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "ghcr.io/org/app, null, latest",
            "ghcr.io/org/app, 1.0.0, 1.0.0",
            "ghcr.io/org/app:2.0.0, null, 2.0.0",
            "ghcr.io/org/app:2.0.0, 2.0.0, 2.0.0",
            "localhost:5000/org/app, null, latest",
    })
    void publishTargetTakesTheTagFromTheReferenceThenTheOptionThenLatest(String ref, String tag, String expectedTag) {
        var target = OciUtils.publishTarget(ref, tag);

        assertThat(target.getTag()).isEqualTo(expectedTag);
        assertThat(target.toString()).isEqualTo(OciUtils.extractRepoBase(ref) + ":" + expectedTag);
    }

    @Test
    void publishTargetRejectsTwoDifferentTags() {
        assertThatThrownBy(() -> OciUtils.publishTarget("ghcr.io/org/app:2.0.0", "3.0.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has the tag '2.0.0', but --tag is '3.0.0'");
    }

    @Test
    void publishTargetRejectsADigest() {
        assertThatThrownBy(() -> OciUtils.publishTarget("ghcr.io/org/app@sha256:abc", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has a digest");
    }

    @Test
    void requireRepositoryRejectsTagAndDigest() {
        assertThat(OciUtils.requireRepository("localhost:5000/org/templates", "--base-ref")).isEqualTo("localhost:5000/org/templates");
        assertThatThrownBy(() -> OciUtils.requireRepository("ghcr.io/org/templates:1.0.0", "--base-ref"))
                .hasMessageContaining("--base-ref must not have a tag or a digest");
        assertThatThrownBy(() -> OciUtils.requireRepository("ghcr.io/org/templates@sha256:abc", "--base-ref"))
                .hasMessageContaining("--base-ref must not have a tag or a digest");
    }

}
