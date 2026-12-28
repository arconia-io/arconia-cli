package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Unit tests for the commands to work with agent skills.
 */
@ExtendWith(OutputCaptureExtension.class)
class SkillsCommandsTests {

    @Test
    void skillsHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills")
                .contains("add")
                .contains("install")
                .contains("list")
                .contains("remove")
                .contains("update")
                .contains("push")
                .contains("collection");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenSkillsWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills")
                .contains("add")
                .contains("collection");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void addHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "add", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills add")
                .contains("--ref")
                .contains("--name")
                .contains("--agent")
                .contains("--collection")
                .contains("--path")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void installHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "install", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills install")
                .contains("--path")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "list", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills list")
                .contains("--path");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void listAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "ls", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills list");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void removeHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "remove", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills remove")
                .contains("--name")
                .contains("-y, --yes")
                .contains("--path");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void removeAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "rm", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills remove");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void updateHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "update", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills update")
                .contains("--name=<name>")
                .doesNotContain("--all")
                .contains("--path")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void updateAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "upgrade", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills update");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void pushHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia skills push")
                .contains("--ref")
                .contains("--path")
                .contains("--tag")
                .contains("--additional-tag")
                .contains("--annotation")
                .contains("--all")
                .contains("--output-report")
                .contains("--registry-insecure");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenAddWithoutRefOrNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "add");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("At least one of --ref or --name must be specified.").contains("Try 'arconia skills add --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenAddWithUnknownAgentThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "add", "--ref", "ghcr.io/org/skills/demo:1.0.0", "--agent", "nope");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Unknown agent vendor 'nope'");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenRemoveWithoutNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "remove");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--name is required");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenUpdateWithAllThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "update", "--all");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("The option --all is unknown");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenPushWithoutRequiredOptionsThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("is required").contains("Usage: arconia skills push");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenProjectDirOptionThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "list", "--project-dir", ".");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--project-dir");
    }

    @Test
    void whenListAndNoSkillsThenSayHowToGetStarted(@TempDir Path projectDir, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "list", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("No skills installed.");
    }

    @Test
    void list(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);

        int exitCode = ArconiaCliRunner.run("skills", "list", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Installed skills (1):")
                .contains("NAME")
                .contains("pull-request")
                .contains("1.2.0")
                .contains("ghcr.io/org/skills/pull-request")
                .contains(".agents/skills/pull-request");
    }

    @Test
    void whenInstallAndNoManifestThenNothingToInstall(@TempDir Path projectDir, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "install", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("No skills declared in skills.json.");
    }

    @Test
    void whenUpdateAndNoSkillsThenNothingToUpdate(@TempDir Path projectDir, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "update", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("No skills installed. Nothing to update.");
    }

    @Test
    void whenUpdateUnknownSkillThenFail(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);

        int exitCode = ArconiaCliRunner.run("skills", "update", "--name", "pull-request,nope", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Not installed: nope.");
    }

    @Test
    void whenRemoveWithYesThenDeleteWithoutAsking(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);

        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "pull-request", "--yes", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Removed skill 'pull-request'.");
        assertThat(projectDir.resolve(".agents/skills/pull-request")).doesNotExist();
        assertThat(projectDir.resolve("skills.lock.json")).content().doesNotContain("pull-request");
    }

    @Test
    void whenRemoveWithoutYesAndNoTerminalThenFailAndKeepFiles(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        assumeTrue(System.console() == null);
        installSkill(projectDir);

        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "pull-request", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("not running in a terminal").contains("--yes");
        assertThat(projectDir.resolve(".agents/skills/pull-request/SKILL.md")).exists();
        assertThat(projectDir.resolve("skills.lock.json")).content().contains("pull-request");
    }

    @Test
    void whenRemoveUnknownSkillThenSaySoAndLeaveTheProjectAlone(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);
        String lockfile = Files.readString(projectDir.resolve("skills.lock.json"));

        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "nope", "--yes", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Not installed: nope.");
        assertThat(projectDir.resolve(".agents/skills/pull-request/SKILL.md")).exists();
        assertThat(projectDir.resolve("skills.lock.json")).hasContent(lockfile);
    }

    @Test
    void whenRemoveInAProjectWithoutSkillsThenNoFilesAreCreated(@TempDir Path projectDir, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "nope", "--yes", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(projectDir).isEmptyDirectory();
    }

    @Test
    void whenPathDoesNotExistThenUsageError(@TempDir Path projectDir, CapturedOutput output) {
        Path missing = projectDir.resolve("missing");

        for (String command : new String[] { "list", "install", "update" }) {
            assertThat(ArconiaCliRunner.run("skills", command, "--path", missing.toString())).as(command).isEqualTo(2);
        }
        assertThat(ArconiaCliRunner.run("skills", "add", "--ref", "localhost:1/skills/demo:1.0.0", "--path", missing.toString())).isEqualTo(2);

        assertThat(output.getErr()).contains("is not an existing directory");
        assertThat(missing).doesNotExist();
    }

    @Test
    void whenAddWithInvalidReferenceThenUsageError(@TempDir Path projectDir, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "add", "--ref", "not a reference", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid skill name 'not a reference'");
        assertThat(projectDir).isEmptyDirectory();
    }

    @Test
    void whenPushAllAndNoSkillsThenFail(@TempDir Path directory, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push", "--all", "--ref", "localhost:5000/skills", "--tag", "1.0.0",
                "--path", directory.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("No skill found in the subdirectories of");
    }

    @Test
    void whenLockfileListsUnrelatedDirectoryThenRemoveLeavesItInPlace(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);
        Files.writeString(Files.createDirectories(projectDir.resolve("src/main")).resolve("App.java"), "class App {}");
        Path lockfile = projectDir.resolve("skills.lock.json");
        Files.writeString(lockfile, Files.readString(lockfile)
                .replace("\"path\": \".agents/skills/pull-request\",", "\"path\": \".agents/skills/pull-request\", \"additionalPaths\": [\"src\", \".\", \"../outside\"],"));

        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "pull-request", "--yes", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("not named after the skill 'pull-request'")
                .contains("it is not inside the project")
                .contains("3 path(s) were left in place");
        assertThat(projectDir.resolve("src/main/App.java")).exists();
        assertThat(projectDir.resolve(".agents/skills/pull-request")).doesNotExist();
    }

    @Test
    void whenRemoveThenVendorSymlinkIsDeleted(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        installSkill(projectDir);
        Path link = Files.createDirectories(projectDir.resolve(".claude/skills")).resolve("pull-request");
        Files.createSymbolicLink(link, Path.of("../../.agents/skills/pull-request"));
        Path lockfile = projectDir.resolve("skills.lock.json");
        Files.writeString(lockfile, Files.readString(lockfile)
                .replace("\"path\": \".agents/skills/pull-request\",", "\"path\": \".agents/skills/pull-request\", \"additionalPaths\": [\".claude/skills/pull-request\"],"));

        int exitCode = ArconiaCliRunner.run("skills", "remove", "--name", "pull-request", "--yes", "--path", projectDir.toString());

        assertThat(exitCode).isZero();
        assertThat(Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)).isFalse();
        assertThat(projectDir.resolve(".claude/skills")).exists();
        assertThat(projectDir.resolve(".agents/skills/pull-request")).doesNotExist();
    }

    @Test
    void whenLockfileIsCorruptThenErrorNamesTheFile(@TempDir Path projectDir, CapturedOutput output) throws IOException {
        Files.writeString(projectDir.resolve("skills.lock.json"), "{ broken");

        int exitCode = ArconiaCliRunner.run("skills", "list", "--path", projectDir.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("skills.lock.json' is not valid")
                .doesNotContain("Unexpected error")
                .doesNotContain("please report it");
    }

    private static void installSkill(Path projectDir) throws IOException {
        Path skillDirectory = Files.createDirectories(projectDir.resolve(".agents/skills/pull-request"));
        Files.writeString(skillDirectory.resolve("SKILL.md"), "# Pull request");
        Files.writeString(projectDir.resolve("skills.lock.json"), """
                {
                  "lockfileVersion": 1,
                  "generatedAt": "2025-06-01T14:32:00Z",
                  "skills": [
                    {
                      "name": "pull-request",
                      "path": ".agents/skills/pull-request",
                      "source": {
                        "registry": "ghcr.io",
                        "repository": "org/skills/pull-request",
                        "tag": "1.2.0",
                        "digest": "sha256:abc123",
                        "ref": "ghcr.io/org/skills/pull-request:1.2.0@sha256:abc123"
                      },
                      "installedAt": "2025-06-01T14:32:00Z"
                    }
                  ]
                }
                """);
    }

    @Test
    void whenPushTagDiffersFromTagInRefThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push", "--ref", "localhost:1/skills/pull-request:2.0.0", "--tag", "1.0.0", "--path", ".");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("has the tag '2.0.0', but --tag is '1.0.0'");
    }

    @Test
    void whenPushAllWithTagInRefThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push", "--all", "--ref", "localhost:1/skills:1.0.0", "--tag", "1.0.0", "--path", ".");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--ref must not have a tag or a digest");
    }

    @Test
    void whenPushTagIsNotAVersionThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("skills", "push", "--ref", "localhost:1/skills/pull-request", "--tag", "latest", "--path", ".");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Tag 'latest' is not a valid semver version").doesNotContain("tag() method");
    }

}
