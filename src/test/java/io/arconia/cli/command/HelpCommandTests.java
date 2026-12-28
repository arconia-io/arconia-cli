package io.arconia.cli.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HelpCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class HelpCommandTests {

    @Test
    void whenNoCommandThenShowRootHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia").contains("Development:");
    }

    @Test
    void whenCommandThenShowCommandHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("help", "build");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia build").contains("--skip-tests");
    }

    @Test
    void whenUnknownCommandThenFail(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("help", "nope");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Unknown command 'arconia nope'");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void helpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("help", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia help");
    }

}
