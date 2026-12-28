package io.arconia.cli.command.template;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to work with project templates.
 */
@ExtendWith(OutputCaptureExtension.class)
class TemplateCommandsTests {

    @Test
    void templateHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template")
                .contains("init")
                .contains("list")
                .contains("push")
                .contains("catalog");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenTemplateWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template")
                .contains("init")
                .contains("list")
                .contains("push")
                .contains("catalog");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void initHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "init", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template init")
                .contains("--name")
                .contains("--description")
                .contains("--type")
                .contains("Default: application")
                .contains("--license")
                .contains("--package-name")
                .contains("--label")
                .contains("--path")
                .contains("--force");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "list", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template list")
                .contains("--name")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "ls", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template list");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void pushHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia template push")
                .contains("--ref=<ref> | --base-ref=<base-ref>")
                .contains("--path")
                .contains("--tag")
                .contains("to 'latest'")
                .contains("--annotation")
                .contains("--output-report")
                .contains("template-push-report.json")
                .contains("--registry-insecure")
                .contains("--registry-skip-tls-verify");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenInitWithoutRequiredOptionsThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "init");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--name is required").contains("Usage: arconia template init");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithoutRefThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("One of --ref or --base-ref must be specified.").contains("Try 'arconia template push --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithRefAndBaseRefThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--ref", "a", "--base-ref", "b");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("mutually exclusive");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void init(@TempDir Path directory, CapturedOutput output) throws Exception {
        int exitCode = ArconiaCliRunner.run("template", "init", "--name", "demo", "--description", "A demo",
                "--label", "spring-boot,http", "--label", "web", "--path", directory.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Template configuration written to");
        assertThat(Files.readString(directory.resolve("project.yml")))
                .contains("name: demo")
                .contains("description: A demo")
                .contains("type: application")
                .contains("- spring-boot")
                .contains("- http")
                .contains("- web");
    }

    @Test
    void whenInitAndFileExistsThenFailUnlessForced(@TempDir Path directory, CapturedOutput output) {
        String[] args = { "template", "init", "--name", "demo", "--description", "A demo", "--path", directory.toString() };
        assertThat(ArconiaCliRunner.run(args)).isZero();

        int exitCode = ArconiaCliRunner.run(args);

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("already exists").contains("--force").doesNotContain("--verbose");

        String[] forcedArgs = { "template", "init", "--name", "other", "--description", "A demo", "--path", directory.toString(), "--force" };
        assertThat(ArconiaCliRunner.run(forcedArgs)).isZero();
        assertThat(directory.resolve("project.yml")).content().contains("name: other");
    }

    @Test
    void whenAnnotationIsMalformedThenUsageError(@TempDir Path directory, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--ref", "localhost:1/templates/demo", "--annotation", "not-a-pair",
                "--path", directory.toString());

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid annotation format 'not-a-pair'").doesNotContain("Unexpected error");
    }

    @Test
    void whenPushWithoutProjectConfigThenErrorWithoutBugReportHint(@TempDir Path directory, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--ref", "localhost:1/templates/demo", "--path", directory.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("project.yml not found in directory").doesNotContain("Unexpected error");
    }

    @Test
    void pushWithDifferentTagsInRefAndOptionIsAUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--ref", "localhost:1/acme/app:2.0.0", "--tag", "3.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("has the tag '2.0.0', but --tag is '3.0.0'");
    }

    @Test
    void pushWithDigestInRefIsAUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--ref", "localhost:1/acme/app@sha256:abc");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("has a digest");
    }

    @Test
    void pushWithTagInBaseRefIsAUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("template", "push", "--base-ref", "localhost:1/acme/templates:1.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--base-ref must not have a tag or a digest");
    }

}
