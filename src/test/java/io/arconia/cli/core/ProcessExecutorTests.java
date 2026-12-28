package io.arconia.cli.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProcessExecutor}.
 */
@DisabledOnOs(OS.WINDOWS)
class ProcessExecutorTests {

    @TempDir
    Path directory;

    @Test
    void returnsExitCodeOfSuccessfulCommand() {
        assertThat(ProcessExecutor.execute(new TestConsole(), directory, List.of("true"), Map.of())).isZero();
    }

    @Test
    void returnsExitCodeOfFailingCommand() {
        assertThat(ProcessExecutor.execute(new TestConsole(), directory, List.of("sh", "-c", "exit 7"), Map.of())).isEqualTo(7);
    }

    @Test
    void runsCommandInGivenDirectoryWithGivenEnvironment() throws IOException {
        int exitCode = ProcessExecutor.execute(new TestConsole(), directory,
                List.of("sh", "-c", "echo \"$MY_VARIABLE\" > output.txt"), Map.of("MY_VARIABLE", "my value"));

        assertThat(exitCode).isZero();
        assertThat(Files.readString(directory.resolve("output.txt"))).isEqualToIgnoringWhitespace("my value");
    }

    @Test
    void whenVerboseThenCommandIsReported() {
        var console = new TestConsole(true);

        ProcessExecutor.execute(console, directory, List.of("true"), Map.of());

        assertThat(console.out()).contains("Executing: true").contains("Path: " + directory);
    }

    @Test
    void whenCommandCannotBeStartedThenFail() {
        assertThatThrownBy(() -> ProcessExecutor.execute(new TestConsole(), directory, List.of("nonexistent-command-xyz"), Map.of()))
            .isInstanceOf(CliException.class)
            .hasMessageContaining("Cannot run 'nonexistent-command-xyz'");
    }

    @Test
    void rejectsEmptyCommand() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> ProcessExecutor.execute(new TestConsole(), directory, List.of(), Map.of()))
            .withMessage("command cannot be null or empty");
    }

}
