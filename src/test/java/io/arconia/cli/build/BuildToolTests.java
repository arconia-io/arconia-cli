package io.arconia.cli.build;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.arconia.cli.core.CliException;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BuildTool} and the creation of a {@link BuildToolRunner}.
 */
class BuildToolTests {

    @TempDir
    Path projectDir;

    @ParameterizedTest
    @CsvSource({ "settings.gradle,GRADLE", "settings.gradle.kts,GRADLE", "build.gradle,GRADLE", "build.gradle.kts,GRADLE", "pom.xml,MAVEN" })
    void detectsBuildToolFromBuildFile(String buildFile, BuildTool expected) throws IOException {
        Files.createFile(projectDir.resolve(buildFile));

        assertThat(BuildTool.detectFromProjectPath(projectDir)).isEqualTo(expected);
        assertThat(BuildToolRunner.create(projectDir, new TestConsole(), java.util.List.of()).getBuildTool()).isEqualTo(expected);
    }

    @Test
    void whenBothGradleAndMavenFilesThenGradleIsUsed() throws IOException {
        Files.createFile(projectDir.resolve("pom.xml"));
        Files.createFile(projectDir.resolve("build.gradle.kts"));

        assertThat(BuildTool.detectFromProjectPath(projectDir)).isEqualTo(BuildTool.GRADLE);
    }

    @Test
    void whenNoBuildFileThenNoBuildTool() {
        assertThat(BuildTool.detectFromProjectPath(projectDir)).isNull();
        assertThatThrownBy(() -> BuildToolRunner.create(projectDir, new TestConsole(), java.util.List.of()))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Cannot detect the build tool");
    }

    @Test
    void whenDirectoryNamedLikeBuildFileThenItIsIgnored() throws IOException {
        Files.createDirectory(projectDir.resolve("pom.xml"));

        assertThat(BuildTool.detectFromProjectPath(projectDir)).isNull();
    }

}
