package io.arconia.cli.build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.testsupport.TestConsole;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.core.CliException;
import io.arconia.cli.openrewrite.OpenRewriteVersions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link GradleRunner}.
 */
class GradleRunnerTests {

    @TempDir
    Path tempDir;

    private static final Path INIT_SCRIPT = Path.of("init-rewrite.gradle");

    GradleRunner runner;

    @BeforeEach
    void setUp() throws IOException {
        File wrapper = tempDir.resolve("gradlew").toFile();
        Files.createFile(wrapper.toPath());
        wrapper.setExecutable(true);

        runner = new GradleRunner(new TestConsole(), List.of(), tempDir);
    }

    @Test
    void buildToolIsGradle() {
        assertThat(runner.getBuildTool()).isEqualTo(BuildTool.GRADLE);
    }

    // -- constructGradleCommand tests --

    @Test
    void buildCommandDefault() {
        var arguments = BuildArguments.builder().build();
        var command = runner.constructGradleCommand("build", arguments);

        assertThat(command).contains("build");
        assertThat(command).noneMatch(argument -> argument.startsWith("--console"));
        assertThat(command).doesNotContain("clean", "-x", "test");
    }

    @Test
    void buildCommandWithClean() {
        var arguments = BuildArguments.builder().clean(true).build();
        var command = runner.constructGradleCommand("build", arguments);

        assertThat(command).containsSubsequence("clean", "build");
    }

    @Test
    void buildCommandWithSkipTests() {
        var arguments = BuildArguments.builder().skipTests(true).build();
        var command = runner.constructGradleCommand("build", arguments);

        assertThat(command).containsSubsequence("-x", "test");
    }

    @Test
    void buildCommandWithParams() {
        var runner = new GradleRunner(new TestConsole(), List.of("--info", "--stacktrace"), tempDir);
        var command = runner.constructGradleCommand("build", BuildArguments.builder().build());

        assertThat(command).contains("--info", "--stacktrace");
    }

    @Test
    void buildCommandWithBuildImageOptions() {
        var imageArguments = BuildImageArguments.builder()
            .imageName("my-image")
            .builderImage("paketobuildpacks/builder")
            .runImage("paketobuildpacks/run")
            .cleanCache(true)
            .publishImage(true)
            .build();
        var arguments = BuildArguments.builder().buildImageArguments(imageArguments).build();
        var command = runner.constructGradleCommand("bootBuildImage", arguments);

        assertThat(command).contains(
            "--imageName=my-image",
            "--builder=paketobuildpacks/builder",
            "--runImage=paketobuildpacks/run",
            "--cleanCache",
            "--publishImage");
    }

    @Test
    void buildCommandWithSingleImagePlatform() {
        var imageArguments = BuildImageArguments.builder()
            .imageName("my-image")
            .imagePlatforms(List.of("linux/amd64"))
            .build();
        var arguments = BuildArguments.builder().buildImageArguments(imageArguments).build();
        var command = runner.constructGradleCommand("bootBuildImage", arguments);

        assertThat(command).contains("--imagePlatform=linux/amd64");
    }

    @Test
    void buildCommandWithMultipleImagePlatformsDoesNotAddFlag() {
        var imageArguments = BuildImageArguments.builder()
            .imageName("my-image")
            .imagePlatforms(List.of("linux/amd64", "linux/arm64"))
            .build();
        var arguments = BuildArguments.builder().buildImageArguments(imageArguments).build();
        var command = runner.constructGradleCommand("bootBuildImage", arguments);

        assertThat(command).noneMatch(arg -> arg.contains("--imagePlatform"));
    }

    @Test
    void buildCommandWithNullImagePlatforms() {
        var imageArguments = BuildImageArguments.builder()
            .imageName("my-image")
            .imagePlatforms(null)
            .build();
        var arguments = BuildArguments.builder().buildImageArguments(imageArguments).build();
        var command = runner.constructGradleCommand("bootBuildImage", arguments);

        assertThat(command).noneMatch(arg -> arg.contains("--imagePlatform"));
    }

    @Test
    void buildCommandWithEmptyImagePlatforms() {
        var imageArguments = BuildImageArguments.builder()
            .imageName("my-image")
            .imagePlatforms(Collections.emptyList())
            .build();
        var arguments = BuildArguments.builder().buildImageArguments(imageArguments).build();
        var command = runner.constructGradleCommand("bootBuildImage", arguments);

        assertThat(command).noneMatch(arg -> arg.contains("--imagePlatform"));
    }

    @Test
    void buildCommandNativeCompile() {
        var arguments = BuildArguments.builder().nativeBuild(true).build();
        var command = runner.constructGradleCommand("nativeCompile", arguments);

        assertThat(command).contains("nativeCompile");
    }

    @Test
    void whenWrapperIsNotExecutableThenFailWithHint() {
        tempDir.resolve("gradlew").toFile().setExecutable(false);

        assertThatThrownBy(() -> runner.constructGradleCommand("build", BuildArguments.builder().build()))
            .isInstanceOf(CliException.class)
            .hasMessageContaining("is not executable")
            .hasMessageContaining("chmod +x gradlew");
    }

    // -- constructRewriteCommand tests --

    @Test
    void rewriteRunCommandRun() {
        var options = RewriteArguments.builder()
            .rewriteRecipeName("org.example.MyRecipe")
            .build();
        var command = runner.constructRewriteRunCommand(options, INIT_SCRIPT);

        assertThat(command).contains("--init-script", INIT_SCRIPT.toAbsolutePath().toString(), "rewriteRun", "--no-parallel");
        assertThat(command).contains("-DpluginVersion=" + OpenRewriteVersions.GRADLE_PLUGIN);
        assertThat(command).contains("-DactiveRecipe=org.example.MyRecipe");
        assertThat(command).doesNotContain("rewriteDryRun");
    }

    @Test
    void rewriteRunCommandDryRun() {
        var options = RewriteArguments.builder()
            .dryRun(true)
            .rewriteRecipeName("org.example.MyRecipe")
            .build();
        var command = runner.constructRewriteRunCommand(options, INIT_SCRIPT);

        assertThat(command).contains("rewriteDryRun");
        assertThat(command).doesNotContain("rewriteRun");
    }

    @Test
    void rewriteRunCommandWithRecipeLibrary() {
        var options = RewriteArguments.builder()
            .rewriteRecipeName("org.example.MyRecipe")
            .rewriteRecipeLibrary("org.example:my-recipes")
            .rewriteRecipeVersion("1.0.0")
            .build();
        var command = runner.constructRewriteRunCommand(options, INIT_SCRIPT);

        assertThat(command).contains("-DrecipeLibrary=org.example:my-recipes");
        assertThat(command).contains("-DrecipeVersion=1.0.0");
    }

    @Test
    void rewriteRunCommandWithRecipeLibraryWithoutVersion() {
        var options = RewriteArguments.builder()
            .rewriteRecipeName("org.example.MyRecipe")
            .rewriteRecipeLibrary("org.example:my-recipes")
            .build();
        var command = runner.constructRewriteRunCommand(options, INIT_SCRIPT);

        assertThat(command).contains("-DrecipeLibrary=org.example:my-recipes");
        assertThat(command).noneMatch(arg -> arg.startsWith("-DrecipeVersion="));
    }

    // -- constructRewriteDiscoverCommand tests --

    @Test
    void rewriteDiscoverCommand() {
        var command = runner.constructRewriteDiscoverCommand(INIT_SCRIPT);

        assertThat(command).contains("--init-script", "rewriteDiscover");
        assertThat(command).contains("-DpluginVersion=" + OpenRewriteVersions.GRADLE_PLUGIN);
    }

}
