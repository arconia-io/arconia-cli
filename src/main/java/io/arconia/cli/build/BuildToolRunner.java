package io.arconia.cli.build;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.ProcessExecutionRequest;
import io.arconia.cli.core.ProcessExecutor;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.openrewrite.UpdateArguments;
import io.arconia.cli.utils.IoUtils;

/**
 * Interface for running build tools (e.g., Gradle, Maven) with common operations
 * for application development, refactoring, and publishing.
 */
public interface BuildToolRunner {

    default void call(List<String> command) {
        call(command, Map.of());
    }

    default void call(List<String> command, Map<String, String> environmentVariables) {
        Assert.notEmpty(command, "command cannot be null or empty");
        Assert.notNull(environmentVariables, "environmentVariables cannot be null");
        int exitCode = ProcessExecutor.execute(ProcessExecutionRequest.builder()
                        .command(command)
                        .targetDirectory(getProjectPath().toFile())
                        .environmentVariables(environmentVariables)
                        .console(getConsole())
                        .build());
        if (exitCode != 0) {
            throw new CliException("Build process failed with exit code %d".formatted(exitCode));
        }
    }

    void build(BuildArguments buildArguments);

    void test(BuildArguments buildArguments);

    void dev(BuildArguments buildArguments);

    void imageBuild(BuildArguments buildArguments);

    void rewriteRun(RewriteArguments rewriteArguments);

    void rewriteDiscover();

    void update(UpdateArguments updateArguments);

    BuildTool getBuildTool();

    Path getProjectPath();

    @Nullable
    File getBuildToolWrapper();

    @Nullable
    File getBuildToolExecutable();

    default String getBuildToolMainCommand() {
        File wrapper = getBuildToolWrapper();
        if (wrapper != null && wrapper.isFile()) {
            getConsole().verbose("Wrapper: %s".formatted(wrapper.getAbsolutePath()));
            return wrapper.getAbsolutePath();
        }

        File executable = getBuildToolExecutable();
        if (executable != null && executable.isFile()) {
            getConsole().verbose("Executable: %s".formatted(executable.getAbsolutePath()));
            return executable.getAbsolutePath();
        }

        throw new CliException("Cannot find any wrapper or executable to run the detected build tool: %s".formatted(getBuildTool()));
    }

    CliConsole getConsole();

    static BuildToolRunner create(CliConsole console, List<String> additionalParameters) {
        return create(IoUtils.getProjectPath(), console, additionalParameters);
    }

    static BuildToolRunner create(Path projectPath, CliConsole console, List<String> additionalParameters) {
        Assert.notNull(projectPath, "projectPath cannot be null");
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");

        var buildTool = BuildTool.detectFromProjectPath(projectPath);

        if (buildTool == null) {
            throw new CliException("Cannot detect the build tool used for the project at %s".formatted(projectPath));
        }

        console.verbose("Project: %s".formatted(projectPath));
        console.verbose("Build tool: %s".formatted(buildTool));

        return switch (buildTool) {
            case GRADLE, GRADLE_KOTLIN -> new GradleRunner(console, additionalParameters, projectPath, buildTool);
            case MAVEN -> new MavenRunner(console, additionalParameters, projectPath);
        };
    }

}
