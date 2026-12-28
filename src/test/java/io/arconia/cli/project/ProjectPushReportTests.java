package io.arconia.cli.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.core.CliException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectPushReport}.
 */
class ProjectPushReportTests {

    @TempDir
    Path tempDir;

    private static final ProjectTemplate TEMPLATE = new ProjectTemplate("my-app", "A test application", "service", "Apache-2.0",
            List.of("java", "spring"), "ghcr.io/org/my-app:1.0.0", "1.0.0", "sha256:abc123");

    @Test
    void whenArtifactsIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectPushReport(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("artifacts cannot be null");
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        Path reportFile = tempDir.resolve("report.json");

        new ProjectPushReport(List.of(TEMPLATE)).save(reportFile);

        assertThat(ProjectPushReport.load(reportFile).artifacts()).containsExactly(TEMPLATE);
    }

    @Test
    void savedReportKeepsTheDocumentedFields() throws IOException {
        Path reportFile = tempDir.resolve("report.json");

        new ProjectPushReport(List.of(TEMPLATE)).save(reportFile);

        assertThat(Files.readString(reportFile))
                .contains("\"artifacts\"", "\"name\"", "\"description\"", "\"type\"", "\"license\"", "\"labels\"", "\"ref\"", "\"tag\"", "\"digest\"")
                .doesNotContain("pinnedRef")
                .endsWith("\n");
    }

    @Test
    void loadIgnoresUnknownFields() throws IOException {
        Path reportFile = tempDir.resolve("report.json");
        Files.writeString(reportFile, """
                { "generatedBy": "something", "artifacts": [ { "name": "my-app", "description": "d", "type": "service",
                  "license": "MIT", "labels": [], "ref": "ghcr.io/org/my-app:1.0.0", "tag": "1.0.0", "digest": "sha256:abc", "extra": 1 } ] }
                """);

        assertThat(ProjectPushReport.load(reportFile).artifacts()).singleElement()
                .satisfies(template -> assertThat(template.name()).isEqualTo("my-app"));
    }

    @Test
    void loadFailsClearlyWhenTheFileIsMissing() {
        assertThatThrownBy(() -> ProjectPushReport.load(tempDir.resolve("missing.json")))
                .isInstanceOf(CliException.class);
    }

}
