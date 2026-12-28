package io.arconia.cli.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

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
 * Tests for the commands delegating to the build tool of a project
 * (development, image, update, and rewrite commands), run against a project with a fake Gradle wrapper recording its arguments.
 */
@DisabledOnOs(OS.WINDOWS)
class BuildToolCommandsTests {

    @TempDir
    Path projectDir;

    private String originalWorkingDirectory;

    @BeforeEach
    void setUp() throws IOException {
        Files.createFile(projectDir.resolve("settings.gradle"));
        Path wrapper = projectDir.resolve("gradlew");
        Files.writeString(wrapper, """
                #!/bin/sh
                echo "$@" > "$(dirname "$0")/arguments.txt"
                exit "$(cat "$(dirname "$0")/exit-code.txt" 2>/dev/null || echo 0)"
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
    void build() throws IOException {
        int exitCode = ArconiaCliRunner.run("build");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("build").doesNotContain("clean");
    }

    @Test
    void buildNative() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--native");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("nativeCompile");
    }

    @Test
    void testNative() throws IOException {
        int exitCode = ArconiaCliRunner.run("test", "--native");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("nativeTest");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void whenBuildToolFailsThenCommandFails(CapturedOutput output) throws IOException {
        Files.writeString(projectDir.resolve("exit-code.txt"), "3");

        int exitCode = ArconiaCliRunner.run("build");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Build process failed with exit code 3");
    }

    @Test
    void buildWithOptions() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--clean", "--skip-tests", "--offline");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("clean build").contains("-x test").contains("--offline");
    }

    @Test
    void whenAdditionalParametersThenPassedToBuildTool() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--clean", "--", "--info", "-Pfoo=bar", "--stacktrace");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("clean build").endsWith("--info -Pfoo=bar --stacktrace");
    }

    @Test
    void whenCommandOptionAfterSeparatorThenPassedToBuildTool() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--", "--info", "--clean");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("build").endsWith("--info --clean");
    }

    @Test
    void whenGlobalOptionBeforeSeparatorThenNotPassedToBuildTool() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--verbose", "--", "--info");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).endsWith("--info").doesNotContain("--verbose");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void whenUnknownOptionWithoutSeparatorThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("build", "--info");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--info").contains("Usage: arconia build");
        assertThat(projectDir.resolve("arguments.txt")).doesNotExist();
    }

    @Test
    void dev() throws IOException {
        int exitCode = ArconiaCliRunner.run("dev", "--test", "--", "--debug-jvm");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("bootTestRun").endsWith("--debug-jvm");
    }

    @Test
    void test() throws IOException {
        int exitCode = ArconiaCliRunner.run("test", "--native", "--", "--tests", "MyTests");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).startsWith("nativeTest").endsWith("--tests MyTests");
    }

    @Test
    void updateGradle() throws IOException {
        int exitCode = ArconiaCliRunner.run("update", "gradle", "--dry-run", "--", "--info");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments())
                .contains("rewriteDryRun")
                .contains("-DactiveRecipe=org.openrewrite.gradle.UpdateGradleWrapper")
                .endsWith("--info");
    }

    @Test
    void updateWithAlias() throws IOException {
        int exitCode = ArconiaCliRunner.run("upgrade", "framework", "--to-version", "1.0");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments())
                .contains("rewriteRun")
                .contains("-DactiveRecipe=io.arconia.rewrite.framework.UpgradeArconia_1_0");
    }

    @Test
    void rewriteRun() throws IOException {
        int exitCode = ArconiaCliRunner.run("rewrite", "run", "--recipe-name", "com.example.MyRecipe", "--dry-run");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).contains("rewriteDryRun").contains("-DactiveRecipe=com.example.MyRecipe");
    }

    @Test
    void rewriteDiscover() throws IOException {
        int exitCode = ArconiaCliRunner.run("rewrite", "discover");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).contains("rewriteDiscover");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void whenMultiArchImageWithoutPublishingThenFail(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", "demo",
                "--image-platform", "linux/amd64,linux/arm64", "--image-platform", "linux/riscv64");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("--publish-image is required for multi-arch builds");
        assertThat(projectDir.resolve("arguments.txt")).doesNotExist();
    }

    private String gradleArguments() throws IOException {
        return Files.readString(projectDir.resolve("arguments.txt")).strip();
    }

    @Test
    void whenUpdateToPatchVersionThenRecipeForItsMinorVersionIsRun() throws IOException {
        int exitCode = ArconiaCliRunner.run("update", "spring-boot", "--to-version", "4.1.2");

        assertThat(exitCode).isZero();
        assertThat(gradleArguments()).contains("-DactiveRecipe=io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_1 ");
    }

}
