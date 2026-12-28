package io.arconia.cli.command.template;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to work with catalogs of project templates.
 */
@ExtendWith(OutputCaptureExtension.class)
class TemplateCatalogCommandsTests {

    @Test
    void catalogHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog")
                .contains("add")
                .contains("update")
                .contains("remove")
                .contains("push");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenCatalogWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog")
                .contains("add")
                .contains("update")
                .contains("remove")
                .contains("push");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void addHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "add", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog add")
                .contains("--name")
                .contains("--ref")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void updateHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "update", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog update")
                .contains("--name");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void upgradeAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "upgrade", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog update");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void removeHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "remove", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog remove")
                .contains("--name");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void rmAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "rm", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog remove");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void pushHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "push", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template catalog push")
                .contains("--ref")
                .contains("--name")
                .contains("--description")
                .contains("--tag")
                .contains("Default: latest")
                .contains("--from-report")
                .contains("template-push-report.json")
                .contains("--template")
                .contains("--annotation")
                .contains("--output-report")
                .contains("template-catalog-push-report.json");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenAddWithoutRequiredOptionsThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "add");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("is required").contains("Usage: arconia template catalog add");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenRemoveWithoutNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "remove");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--name is required");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithoutTemplatesThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "push", "--ref", "ghcr.io/acme/catalog", "--name", "acme");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("At least one of --from-report or --template must be specified.").contains("Try 'arconia template catalog push --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenAddWithNameEscapingTheCacheDirectoryThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "catalog", "add", "--name", "../../tmp/x", "--ref", "localhost:1/templates/catalog:1.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid catalog name '../../tmp/x'");
    }

}
