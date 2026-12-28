package io.arconia.cli.command.rewrite;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to work with OpenRewrite recipes.
 */
@ExtendWith(OutputCaptureExtension.class)
class RewriteCommandsTests {

    @Test
    void rewriteHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia rewrite")
                .contains("run")
                .contains("discover");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenRewriteWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia rewrite")
                .contains("run")
                .contains("discover");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void runHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite", "run", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia rewrite run")
                .contains("--recipe-name")
                .contains("--recipe-library")
                .contains("--recipe-version")
                .contains("--dry-run")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void discoverHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite", "discover", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia rewrite discover")
                .contains("<param>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenRunWithoutRecipeNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite", "run");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--recipe-name is required").contains("Usage: arconia rewrite run");
    }

    @Test
    void whenRecipeVersionWithoutRecipeLibraryThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("rewrite", "run", "--recipe-name", "com.example.MyRecipe", "--recipe-version", "1.2.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr())
                .contains("--recipe-version requires --recipe-library")
                .contains("Try 'arconia rewrite run --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

}
