package io.arconia.cli.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.core.CliVersion;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VersionCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class VersionCommandTests {

    @Test
    void version(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("version");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("arconia version: " + CliVersion.VALUE);
    }

    @Test
    void sameOutputAsVersionOption(CapturedOutput output) {
        ArconiaCliRunner.run("version");
        String fromCommand = output.getOut();

        ArconiaCliRunner.run("--version");

        assertThat(output.getOut()).isEqualTo(fromCommand + fromCommand);
    }

    @Test
    void helpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("version", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: arconia version");
    }

}
