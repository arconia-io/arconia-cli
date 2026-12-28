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
 * Tests for the commands delegating to the build tool of a project, run against
 * a Maven project with a fake Maven wrapper recording its arguments.
 */
@DisabledOnOs(OS.WINDOWS)
class MavenBuildToolCommandsTests {

    @TempDir
    Path projectDir;

    private String originalWorkingDirectory;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(projectDir.resolve("pom.xml"), "<project/>");
        Path wrapper = projectDir.resolve("mvnw");
        Files.writeString(wrapper, """
                #!/bin/sh
                echo "$@" > "$(dirname "$0")/arguments.txt"
                echo "$ARCONIA_BOOTSTRAP_MODE" > "$(dirname "$0")/bootstrap-mode.txt"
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
        assertThat(mavenArguments()).isEqualTo("package");
    }

    @Test
    void buildWithOptions() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--clean", "--skip-tests", "--offline");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).isEqualTo("clean package -DskipTests --offline");
    }

    @Test
    void buildNative() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--native");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).isEqualTo("native:compile -Pnative");
    }

    @Test
    void whenAdditionalParametersThenPassedToBuildTool() throws IOException {
        int exitCode = ArconiaCliRunner.run("build", "--", "-X", "-DmyProperty=value");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).isEqualTo("package -X -DmyProperty=value");
    }

    @Test
    void test() throws IOException {
        int exitCode = ArconiaCliRunner.run("test");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).isEqualTo("test");
        assertThat(projectDir.resolve("bootstrap-mode.txt")).content().isEqualToIgnoringWhitespace("TEST");
    }

    @Test
    void testNative() throws IOException {
        int exitCode = ArconiaCliRunner.run("test", "--native");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).isEqualTo("test -PnativeTest");
    }

    @Test
    void dev() throws IOException {
        int exitCode = ArconiaCliRunner.run("dev");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).startsWith("spring-boot:run");
        assertThat(projectDir.resolve("bootstrap-mode.txt")).content().isEqualToIgnoringWhitespace("DEV");
    }

    @Test
    void devFromTestClasspath() throws IOException {
        int exitCode = ArconiaCliRunner.run("dev", "--test");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).startsWith("spring-boot:test-run");
    }

    @Test
    void imageBuildWithBuildpacks() throws IOException {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "-t", "ghcr.io/acme/demo:1.0.0", "--publish-image");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments())
                .startsWith("spring-boot:build-image")
                .contains("-Dspring-boot.build-image.imageName=ghcr.io/acme/demo:1.0.0")
                .contains("-Dspring-boot.build-image.publish=true");
    }

    @Test
    void updateMaven() throws IOException {
        int exitCode = ArconiaCliRunner.run("update", "maven", "--dry-run");

        assertThat(exitCode).isZero();
        assertThat(mavenArguments()).contains("dryRun").contains("-Drewrite.activeRecipes=");
    }

    @Test
    void updateMavenUsesPinnedOpenRewriteLibrary() throws IOException {
        ArconiaCliRunner.run("update", "maven");

        assertThat(mavenArguments())
                .contains("org.openrewrite:rewrite-maven:8.")
                .doesNotContain("org.openrewrite:rewrite-maven:LATEST");
    }

    @Test
    void updateSpringBootResolvesTheSameLibrariesAsRewriteRun() throws IOException {
        ArconiaCliRunner.run("update", "spring-boot", "--to-version", "4.1");

        assertThat(mavenArguments())
                .contains("-Drewrite.activeRecipes=io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_1")
                .contains("io.arconia.migrations:rewrite-spring:LATEST")
                .contains("org.openrewrite:rewrite-java:8.");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void whenUpdatingGradleInMavenProjectThenFail(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("update", "gradle");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("This project uses Maven: there is no Gradle to update.");
        assertThat(projectDir.resolve("arguments.txt")).doesNotExist();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void whenBuildToolFailsThenCommandFails(CapturedOutput output) throws IOException {
        Files.writeString(projectDir.resolve("exit-code.txt"), "1");

        int exitCode = ArconiaCliRunner.run("build");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Build process failed with exit code 1");
    }

    private String mavenArguments() throws IOException {
        return Files.readString(projectDir.resolve("arguments.txt")).strip();
    }

}
