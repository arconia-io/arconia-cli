package io.arconia.cli.build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.openrewrite.OpenRewriteVersions;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.utils.IoUtils;

/**
 * {@link BuildToolRunner} implementation for Gradle projects.
 */
public final class GradleRunner extends BuildToolRunner {

    private static final String REWRITE_INIT_SCRIPT = "openrewrite/init-rewrite.gradle";

    public GradleRunner(CliConsole console, List<String> additionalParameters, Path projectPath) {
        super(console, additionalParameters, projectPath);
    }

    @Override
    public BuildTool getBuildTool() {
        return BuildTool.GRADLE;
    }

    @Override
    public void build(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructGradleCommand(buildArguments.nativeBuild() ? "nativeCompile" : "build", buildArguments));
    }

    @Override
    public void test(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructGradleCommand(buildArguments.nativeBuild() ? "nativeTest" : "test", buildArguments),
                Map.of(BootstrapMode.ENV_VAR_KEY, BootstrapMode.TEST.toString()));
    }

    @Override
    public void dev(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructGradleCommand(buildArguments.testClasspath() ? "bootTestRun" : "bootRun", buildArguments),
                Map.of(BootstrapMode.ENV_VAR_KEY, BootstrapMode.DEV.toString()));
    }

    @Override
    public void imageBuild(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructGradleCommand("bootBuildImage", buildArguments));
    }

    @Override
    public void rewriteRun(RewriteArguments rewriteArguments) {
        Assert.notNull(rewriteArguments, "rewriteArguments cannot be null");
        withRewriteInitScript(initScript -> call(constructRewriteRunCommand(rewriteArguments, initScript)));
    }

    @Override
    public void rewriteDiscover() {
        withRewriteInitScript(initScript -> call(constructRewriteDiscoverCommand(initScript)));
    }

    @Override
    @Nullable
    protected File findWrapper() {
        return IoUtils.getBuildToolWrapper(projectPath, "gradlew", "gradlew.bat");
    }

    @Override
    @Nullable
    protected File findExecutable() {
        return IoUtils.getExecutable("gradle");
    }

    // Package-private for testability

    List<String> constructGradleCommand(String task, BuildArguments buildArguments) {
        List<String> command = new ArrayList<>();
        command.add(mainCommand());

        if (buildArguments.clean()) {
            command.add("clean");
        }
        command.add(task);

        if (buildArguments.skipTests()) {
            command.add("-x");
            command.add("test");
        }
        if (buildArguments.offline()) {
            command.add("--offline");
        }
        if (buildArguments.buildImageArguments() != null) {
            addBuildImageArguments(command, buildArguments.buildImageArguments());
        }

        command.addAll(additionalParameters);
        return command;
    }

    List<String> constructRewriteRunCommand(RewriteArguments rewriteArguments, Path initScript) {
        List<String> command = rewriteCommand(initScript, rewriteArguments.dryRun() ? "rewriteDryRun" : "rewriteRun");

        command.add("-DactiveRecipe=" + rewriteArguments.rewriteRecipeName());
        if (StringUtils.hasText(rewriteArguments.rewriteRecipeLibrary())) {
            command.add("-DrecipeLibrary=" + rewriteArguments.rewriteRecipeLibrary());
            if (StringUtils.hasText(rewriteArguments.rewriteRecipeVersion())) {
                command.add("-DrecipeVersion=" + rewriteArguments.rewriteRecipeVersion());
            }
        }
        if (rewriteArguments.rewriteConfigFile() != null) {
            command.add("-DrewriteConfigFile=" + rewriteArguments.rewriteConfigFile().toAbsolutePath());
        }
        command.add("--no-parallel");

        command.addAll(additionalParameters);
        return command;
    }

    List<String> constructRewriteDiscoverCommand(Path initScript) {
        List<String> command = rewriteCommand(initScript, "rewriteDiscover");
        command.addAll(additionalParameters);
        return command;
    }

    private List<String> rewriteCommand(Path initScript, String task) {
        List<String> command = new ArrayList<>();
        command.add(mainCommand());
        command.add("--init-script");
        command.add(initScript.toAbsolutePath().toString());
        command.add(task);
        command.add("-DpluginVersion=" + OpenRewriteVersions.GRADLE_PLUGIN);
        return command;
    }

    /**
     * Makes the init script applying the OpenRewrite plugin available as a file
     * for the duration of the given action.
     */
    private void withRewriteInitScript(Consumer<Path> action) {
        Path initScript;
        try {
            initScript = IoUtils.copyFileToTemp(REWRITE_INIT_SCRIPT);
        }
        catch (IOException ex) {
            throw new CliException("Failed to copy OpenRewrite init script", ex);
        }

        try {
            action.accept(initScript);
        }
        finally {
            try {
                Files.deleteIfExists(initScript);
            }
            catch (IOException ex) {
                console.verbose("Could not delete %s".formatted(initScript));
            }
        }
    }

    private static void addBuildImageArguments(List<String> command, BuildImageArguments imageArguments) {
        if (StringUtils.hasText(imageArguments.imageName())) {
            command.add("--imageName=%s".formatted(imageArguments.imageName()));
        }
        if (StringUtils.hasText(imageArguments.builderImage())) {
            command.add("--builder=%s".formatted(imageArguments.builderImage()));
        }
        if (StringUtils.hasText(imageArguments.runImage())) {
            command.add("--runImage=%s".formatted(imageArguments.runImage()));
        }
        if (imageArguments.cleanCache()) {
            command.add("--cleanCache");
        }
        if (imageArguments.publishImage()) {
            command.add("--publishImage");
        }
        if (!CollectionUtils.isEmpty(imageArguments.imagePlatforms()) && imageArguments.imagePlatforms().size() == 1) {
            command.add("--imagePlatform=%s".formatted(imageArguments.imagePlatforms().getFirst()));
        }
    }

}
