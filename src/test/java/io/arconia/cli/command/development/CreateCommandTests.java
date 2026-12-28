package io.arconia.cli.command.development;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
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

    @Test
    void whenNameOrTemplateMissingThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("is required").contains("Usage: arconia create");
    }

    @Test
    void whenNameIsAPathThenUsageError(@TempDir Path directory, CapturedOutput output) {
        for (String name : List.of("../outside", "a/b", "..")) {
            int exitCode = ArconiaCliRunner.run("create", "--name", name, "--template", "localhost:1/templates/demo:1.0.0",
                    "--path", directory.toString());

            assertThat(exitCode).as(name).isEqualTo(2);
        }
        assertThat(output.getErr()).contains("Invalid project name '../outside'");
        assertThat(directory).isEmptyDirectory();
        assertThat(directory.resolveSibling("outside")).doesNotExist();
    }

    @Test
    void whenTargetDirectoryExistsThenFailBeforeDownloading(@TempDir Path directory, CapturedOutput output) throws IOException {
        Path existing = Files.createDirectory(directory.resolve("my-app"));
        Files.writeString(existing.resolve("notes.md"), "mine");

        // Nothing listens on this port: reaching the registry would produce a different error.
        int exitCode = ArconiaCliRunner.run("create", "--name", "my-app", "--template", "localhost:1/templates/demo:1.0.0",
                "--path", directory.toString());

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("already exists. Choose a different name or path.");
        assertThat(existing.resolve("notes.md")).hasContent("mine");
    }

    @Test
    void whenPackageNameIsNotValidThenUsageErrorBeforeDownloading(@TempDir Path directory, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create", "--name", "my-app", "--template", "localhost:1/templates/demo:1.0.0",
                "--package-name", "com.example.my-app", "--path", directory.toString());

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("'com.example.my-app' is not a valid Java package name");
        assertThat(directory).isEmptyDirectory();
    }

    @Test
    void whenGroupIsNotValidThenUsageError(@TempDir Path directory, CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("create", "--name", "my-app", "--template", "localhost:1/templates/demo:1.0.0",
                "--group", "com example", "--path", directory.toString());

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("'com example' is not a valid group ID");
    }

}
