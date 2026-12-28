package io.arconia.cli.command.development;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BuildCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class BuildCommandTests {

    @Test
    void helpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("build", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia build")
                .contains("--clean").contains("--skip-tests").contains("--native").contains("--offline").contains("<param>")
                .contains("--verbose")
                .contains("--debug");
        assertThat(output.getErr()).isEmpty();
    }

}
