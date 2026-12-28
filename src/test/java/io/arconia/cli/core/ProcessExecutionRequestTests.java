package io.arconia.cli.core;

import java.io.File;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProcessExecutionRequest}.
 */
class ProcessExecutionRequestTests {

    @TempDir
    File tempDir;

    @Test
    void buildsSuccessfullyWithRequiredFields() {
        var request = ProcessExecutionRequest.builder()
                .command(List.of("echo", "hello"))
                .targetDirectory(tempDir)
                .console(new TestConsole())
                .build();

        assertThat(request.command()).containsExactly("echo", "hello");
        assertThat(request.targetDirectory()).isEqualTo(tempDir);
        assertThat(request.environmentVariables()).isEmpty();
        assertThat(request.console()).isNotNull();
    }

    @Test
    void buildsSuccessfullyWithAllFields() {
        var request = ProcessExecutionRequest.builder()
                .command(List.of("echo", "hello"))
                .targetDirectory(tempDir)
                .environmentVariables(Map.of("MY_VAR", "my_value"))
                .console(new TestConsole())
                .build();

        assertThat(request.command()).containsExactly("echo", "hello");
        assertThat(request.environmentVariables()).containsEntry("MY_VAR", "my_value");
    }

    @Test
    void whenCommandIsNullThenThrow() {
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .targetDirectory(tempDir)
                .console(new TestConsole())
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("command cannot be null or empty");
    }

    @Test
    void whenCommandIsEmptyThenThrow() {
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .command(List.of())
                .targetDirectory(tempDir)
                .console(new TestConsole())
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("command cannot be null or empty");
    }

    @Test
    void whenTargetDirectoryIsNullThenThrow() {
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .command(List.of("true"))
                .console(new TestConsole())
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("targetDirectory cannot be null");
    }

    @Test
    void whenTargetDirectoryDoesNotExistThenThrow() {
        var nonExistentDir = new File(tempDir, "does-not-exist");
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .command(List.of("true"))
                .targetDirectory(nonExistentDir)
                .console(new TestConsole())
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("targetDirectory must be an existing directory");
    }

    @Test
    void whenEnvironmentVariablesIsNullThenThrow() {
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .command(List.of("true"))
                .targetDirectory(tempDir)
                .environmentVariables(null)
                .console(new TestConsole())
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("environmentVariables cannot be null");
    }

    @Test
    void whenConsoleIsNullThenThrow() {
        assertThatThrownBy(() -> ProcessExecutionRequest.builder()
                .command(List.of("true"))
                .targetDirectory(tempDir)
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("console cannot be null");
    }

    @Test
    void environmentVariablesDefaultsToEmpty() {
        var request = ProcessExecutionRequest.builder()
                .command(List.of("true"))
                .targetDirectory(tempDir)
                .console(new TestConsole())
                .build();

        assertThat(request.environmentVariables()).isEmpty();
    }

}
