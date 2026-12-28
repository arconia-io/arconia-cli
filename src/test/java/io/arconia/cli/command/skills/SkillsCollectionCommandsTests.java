package io.arconia.cli.command.skills;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to work with collections of agent skills.
 */
@ExtendWith(OutputCaptureExtension.class)
class SkillsCollectionCommandsTests {

    @Test
    void collectionHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection")
                .contains("add")
                .contains("list")
                .contains("update")
                .contains("remove")
                .contains("push");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenCollectionWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection")
                .contains("add")
                .contains("list")
                .contains("update")
                .contains("remove")
                .contains("push");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void addHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "add", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection add")
                .contains("--name")
                .contains("--ref")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "list", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection list")
                .contains("--ref=<ref> | --name=<name>");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "ls", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection list");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void updateHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "update", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection update")
                .contains("--name");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void updateAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "upgrade", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection update");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void removeHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "remove", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection remove")
                .contains("--name");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void removeAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "rm", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection remove");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void pushHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "push", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills collection push")
                .contains("--ref")
                .contains("--name")
                .contains("--tag")
                .contains("--additional-tag")
                .contains("--from-report")
                .contains("--skill")
                .contains("--description")
                .contains("--annotation")
                .contains("--output-report");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenAddWithoutRequiredOptionsThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "add");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("is required").contains("Usage: arconia skills collection add");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenRemoveWithoutNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "remove");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--name is required");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenListWithRefAndNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "list", "--ref", "a", "--name", "b");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("mutually exclusive");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithoutSkillsThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "push", "--ref", "ghcr.io/org/collection", "--name", "acme", "--tag", "1.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("At least one of --from-report or --skill must be specified.").contains("Try 'arconia skills collection push --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithNonSemverTagThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "push", "--ref", "ghcr.io/org/collection", "--name", "acme", "--tag", "latest", "--skill", "ghcr.io/org/skills/demo:1.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Tag 'latest' is not a valid semver version").contains("--additional-tag");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithDescriptionAndNoAnnotationsThenDescriptionIsAccepted(CapturedOutput output) {
        // Nothing listens on this port: the command must get as far as contacting the registry.
        int exitCode = ArconiaCliRunner.run("skills", "collection", "push", "--ref", "localhost:1/collections/demo", "--name", "demo",
                "--tag", "1.0.0", "--description", "A demo collection", "--skill", "localhost:1/skills/demo:1.0.0", "--registry-insecure");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).doesNotContain("UnsupportedOperationException");
    }

    @Test
    void whenAddWithNameEscapingTheCacheDirectoryThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "collection", "add", "--name", "../../tmp/x", "--ref", "localhost:1/collections/demo:1.0.0");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid collection name '../../tmp/x'");
    }

}
