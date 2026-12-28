package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ArtifactPublishReport}.
 */
class ArtifactPublishReportTests {

    @TempDir
    Path tempDir;

    private static final ArtifactEntry SKILL = new ArtifactEntry("pull-request", "ghcr.io/org/skills/pull-request:1.2.0",
            "1.2.0", "sha256:abc123", "Creates pull requests");

    @Test
    void defaultFilenames() {
        assertThat(ArtifactPublishReport.DEFAULT_SKILLS_FILENAME).isEqualTo("publish-skills-report.json");
        assertThat(ArtifactPublishReport.DEFAULT_COLLECTION_FILENAME).isEqualTo("publish-skills-collection-report.json");
    }

    @Test
    void ofStampsTheReportWithTheCurrentTime() {
        ArtifactPublishReport report = ArtifactPublishReport.of(List.of(SKILL));

        assertThat(report.publishedAt()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z");
        assertThat(report.artifacts()).containsExactly(SKILL);
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        Path reportFile = tempDir.resolve("report.json");
        ArtifactPublishReport report = ArtifactPublishReport.of(List.of(SKILL,
                new ArtifactEntry("review", "ghcr.io/org/skills/review:2.0.0", "2.0.0", "sha256:def456", null)));

        report.save(reportFile);

        assertThat(ArtifactPublishReport.load(reportFile)).isEqualTo(report);
        assertThat(Files.readString(reportFile)).doesNotContain("pinnedRef").endsWith("\n");
    }

    @Test
    void pinnedRefUsesTheDigestInsteadOfTheTag() {
        assertThat(SKILL.pinnedRef()).isEqualTo("ghcr.io/org/skills/pull-request@sha256:abc123");
        assertThat(new ArtifactEntry("pr", "localhost:5000/skills/pr:1.0.0", "1.0.0", "sha256:1", null).pinnedRef())
                .isEqualTo("localhost:5000/skills/pr@sha256:1");
    }

    @Test
    void entryRequiresNameRefVersionAndDigest() {
        assertThatThrownBy(() -> new ArtifactEntry("", "ref", "1.0.0", "sha256:1", null)).hasMessageContaining("name cannot be empty");
        assertThatThrownBy(() -> new ArtifactEntry("n", " ", "1.0.0", "sha256:1", null)).hasMessageContaining("ref cannot be empty");
        assertThatThrownBy(() -> new ArtifactEntry("n", "ref", null, "sha256:1", null)).hasMessageContaining("version cannot be empty");
        assertThatThrownBy(() -> new ArtifactEntry("n", "ref", "1.0.0", "", null)).hasMessageContaining("digest cannot be empty");
    }

    @Test
    void reportRequiresPublishedAtAndArtifacts() {
        assertThatThrownBy(() -> new ArtifactPublishReport("", List.of())).hasMessageContaining("publishedAt cannot be null or empty");
        assertThatThrownBy(() -> new ArtifactPublishReport("2026-01-01T00:00:00Z", null)).hasMessageContaining("artifacts cannot be null");
    }

}
