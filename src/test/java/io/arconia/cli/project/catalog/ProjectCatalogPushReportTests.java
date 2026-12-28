package io.arconia.cli.project.catalog;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCatalogPushReport}.
 */
class ProjectCatalogPushReportTests {

    @TempDir
    Path tempDir;

    @Test
    void whenArtifactsIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCatalogPushReport(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("artifacts cannot be null");
    }

    @Test
    void entryRequiresEveryField() {
        assertThatThrownBy(() -> new ProjectCatalogPushReport.ArtifactEntry("", "d", "ref", "1.0.0", "sha256:abc"))
                .hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new ProjectCatalogPushReport.ArtifactEntry("n", "d", "ref", "1.0.0", null))
                .hasMessageContaining("digest cannot be null or empty");
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        Path reportFile = tempDir.resolve("catalog-report.json");
        var report = new ProjectCatalogPushReport(List.of(new ProjectCatalogPushReport.ArtifactEntry(
                "spring-templates", "A catalog", "ghcr.io/org/catalogs/spring-templates:1.0.0", "1.0.0", "sha256:abc123")));

        report.save(reportFile);

        assertThat(ProjectCatalogPushReport.load(reportFile)).isEqualTo(report);
    }

}
