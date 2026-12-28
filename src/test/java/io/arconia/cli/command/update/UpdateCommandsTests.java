package io.arconia.cli.command.update;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to update a Java project.
 */
@ExtendWith(OutputCaptureExtension.class)
class UpdateCommandsTests {

    @Test
    void updateHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update")
                .contains("framework")
                .contains("gradle")
                .contains("maven")
                .contains("spring-ai")
                .contains("spring-boot");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenUpdateWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update")
                .contains("gradle");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void upgradeAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("upgrade", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void gradleHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "gradle", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update gradle")
                .contains("--dry-run")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void mavenHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "maven", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update maven")
                .contains("--dry-run")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void frameworkHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "framework", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update framework")
                .contains("--dry-run")
                .contains("--to-version")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void springAiHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "spring-ai", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update spring-ai")
                .contains("--dry-run")
                .contains("--to-version")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void springBootHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "spring-boot", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia update spring-boot")
                .contains("--dry-run")
                .contains("--to-version")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenGradleDoesNotSupportToVersionThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "gradle", "--to-version", "9.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--to-version").contains("Usage: arconia update gradle");
    }

}
