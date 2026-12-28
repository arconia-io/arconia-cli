package io.arconia.cli.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.core.CliVersion;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ArconiaCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class ArconiaCommandTests {

    @Test
    void whenNoArgumentsThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run();

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia").contains("Development:").contains("build");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void helpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia").contains("--verbose").contains("--debug");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void shortHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("-h");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia");
    }

    @Test
    void versionOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("--version");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains(CliVersion.VALUE);
    }

    @Test
    void shortVersionOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("-v");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains(CliVersion.VALUE);
    }

    @Test
    void whenUnknownCommandThenUsageErrorWithSuggestion(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("bild");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Did you mean: build?");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenUnknownOptionThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create", "--nope");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr())
                .contains("--nope")
                .contains("Usage: arconia create")
                .contains("Try 'arconia create --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

}
