package io.arconia.cli.command.development;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CreateCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class CreateCommandTests {

    @Test
    void helpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia create")
                .contains("--name").contains("--template").contains("--group").contains("Default: com.example").contains("--description").contains("--package-name").contains("--path").contains("--registry-insecure").contains("--registry-skip-tls-verify")
                .contains("--verbose")
                .contains("--debug");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenUnknownOptionThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create", "--nope");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--nope").contains("Usage: arconia create");
    }

}
