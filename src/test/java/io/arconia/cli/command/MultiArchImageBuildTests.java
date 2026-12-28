package io.arconia.cli.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for building a container image for several platforms with Buildpacks, run against
 * a project with a fake Gradle wrapper that records each invocation and fails for one platform on request.
 */
@DisabledOnOs(OS.WINDOWS)
@ExtendWith(OutputCaptureExtension.class)
class MultiArchImageBuildTests {

    private static final String IMAGE = "localhost:1/acme/demo:1.0";

    @TempDir
    Path projectDir;

    private String originalWorkingDirectory;

    @BeforeEach
    void setUp() throws IOException {
        Files.createFile(projectDir.resolve("settings.gradle"));
        Path wrapper = projectDir.resolve("gradlew");
        Files.writeString(wrapper, """
                #!/bin/sh
                echo "$@" >> "$(dirname "$0")/calls.txt"
                failing="$(cat "$(dirname "$0")/failing-platform.txt" 2>/dev/null)"
                if [ -n "$failing" ]; then
                    case "$*" in *"--imagePlatform=$failing"*) exit 1 ;; esac
                fi
                exit 0
                """);
        Files.setPosixFilePermissions(wrapper, PosixFilePermissions.fromString("rwxr-xr-x"));

        originalWorkingDirectory = System.getProperty("user.dir");
        System.setProperty("user.dir", projectDir.toString());
    }

    @AfterEach
    void tearDown() {
        System.setProperty("user.dir", originalWorkingDirectory);
    }

    @Test
    void buildsAndPublishesOneImagePerPlatformBeforeCreatingTheIndex(CapturedOutput output) throws IOException {
        // Nothing listens on the registry port: the command fails when it gets to pushing the index.
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", IMAGE, "--publish-image", "--clean", "--clean-cache",
                "--image-platform", "linux/amd64,linux/arm64", "--image-platform", "linux/amd64");

        List<String> calls = calls();
        assertThat(calls).hasSize(2);
        assertThat(calls.get(0))
                .startsWith("clean bootBuildImage")
                .contains("--imageName=" + IMAGE + "-linux-amd64", "--imagePlatform=linux/amd64", "--publishImage", "--cleanCache");
        assertThat(calls.get(1))
                .startsWith("bootBuildImage")
                .contains("--imageName=" + IMAGE + "-linux-arm64", "--imagePlatform=linux/arm64", "--publishImage")
                .doesNotContain("--cleanCache");
        assertThat(output.getOut()).contains("Pushed platform images:", IMAGE + "-linux-amd64", IMAGE + "-linux-arm64");
        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).doesNotContain("Build process failed");
    }

    @Test
    void whenPlatformIsNotValidThenUsageErrorBeforeBuildingAnything(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", IMAGE, "--publish-image",
                "--image-platform", "linux/amd64,arm64");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid platform 'arm64'");
        assertThat(projectDir.resolve("calls.txt")).doesNotExist();
    }

    @Test
    void whenImageNameHasNoTagThenUsageErrorBeforeBuildingAnything(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", "localhost:1/acme/demo", "--publish-image",
                "--image-platform", "linux/amd64,linux/arm64");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("must include a tag");
        assertThat(projectDir.resolve("calls.txt")).doesNotExist();
    }

    @Test
    void whenNotPublishingThenUsageErrorBeforeBuildingAnything(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", IMAGE, "--image-platform", "linux/amd64,linux/arm64");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--publish-image is required to build an image for several platforms");
        assertThat(projectDir.resolve("calls.txt")).doesNotExist();
    }

    @Test
    void whenOnePlatformFailsThenStopAndListWhatWasPushed(CapturedOutput output) throws IOException {
        Files.writeString(projectDir.resolve("failing-platform.txt"), "linux/arm64");

        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", IMAGE, "--publish-image",
                "--image-platform", "linux/amd64,linux/arm64,linux/riscv64");

        assertThat(exitCode).isEqualTo(1);
        assertThat(calls()).hasSize(2);
        assertThat(output.getErr())
                .contains("Build process failed with exit code 1 (platform linux/arm64).")
                .contains("Already pushed: " + IMAGE + "-linux-amd64.");
        assertThat(output.getOut()).doesNotContain("Pushed platform images:");
    }

    @Test
    void singlePlatformIsBuiltInOneCall() throws IOException {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", IMAGE, "--image-platform", "linux/arm64");

        assertThat(exitCode).isZero();
        assertThat(calls()).containsExactly("bootBuildImage --imageName=" + IMAGE + " --imagePlatform=linux/arm64");
    }

    private List<String> calls() throws IOException {
        return Files.readAllLines(projectDir.resolve("calls.txt"));
    }

}
