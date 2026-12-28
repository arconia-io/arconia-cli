package io.arconia.cli.build;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.ProcessExecutor;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.utils.IoUtils;

/**
 * Runs the build tool of a project to build, test, run and refactor it.
 */
public abstract sealed class BuildToolRunner permits GradleRunner, MavenRunner {

    protected final CliConsole console;
    protected final List<String> additionalParameters;
    protected final Path projectPath;

    protected BuildToolRunner(CliConsole console, List<String> additionalParameters, Path projectPath) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");
        Assert.notNull(projectPath, "projectPath cannot be null");
        this.console = console;
        this.additionalParameters = List.copyOf(additionalParameters);
        this.projectPath = projectPath;
    }

    /**
     * Creates the runner for the build tool of the project in the current working directory.
     */
    public static BuildToolRunner create(CliConsole console, List<String> additionalParameters) {
        return create(IoUtils.getProjectPath(), console, additionalParameters);
    }

    /**
     * Creates the runner for the build tool of the project in the given directory.
     *
     * @param additionalParameters parameters passed as they are to the build tool, after the ones set by the CLI
     */
    public static BuildToolRunner create(Path projectPath, CliConsole console, List<String> additionalParameters) {
        Assert.notNull(projectPath, "projectPath cannot be null");
        Assert.notNull(console, "console cannot be null");

        BuildTool buildTool = BuildTool.detectFromProjectPath(projectPath);
        if (buildTool == null) {
            throw new CliException("Cannot detect the build tool used for the project at %s".formatted(projectPath));
        }

        console.verbose("Project: %s".formatted(projectPath));
        console.verbose("Build tool: %s".formatted(buildTool));

        return switch (buildTool) {
            case GRADLE -> new GradleRunner(console, additionalParameters, projectPath);
            case MAVEN -> new MavenRunner(console, additionalParameters, projectPath);
        };
    }

    public abstract BuildTool getBuildTool();

    public abstract void build(BuildArguments buildArguments);

    public abstract void test(BuildArguments buildArguments);

    public abstract void dev(BuildArguments buildArguments);

    public abstract void imageBuild(BuildArguments buildArguments);

    /**
     * Runs an OpenRewrite recipe on the project.
     */
    public abstract void rewriteRun(RewriteArguments rewriteArguments);

    /**
     * Lists the OpenRewrite recipes available to the project.
     */
    public abstract void rewriteDiscover();

    /**
     * The wrapper script of the build tool in the project, if any.
     */
    @Nullable
    protected abstract File findWrapper();

    /**
     * The build tool installed on the machine, if any.
     */
    @Nullable
    protected abstract File findExecutable();

    /**
     * The command to start the build tool with: the wrapper of the project if it has one,
     * otherwise the build tool installed on the machine.
     */
    protected String mainCommand() {
        File wrapper = findWrapper();
        if (wrapper != null && wrapper.isFile()) {
            if (!wrapper.canExecute()) {
                throw new CliException("'%s' is not executable. Run 'chmod +x %s' and try again.".formatted(wrapper, wrapper.getName()));
            }
            console.verbose("Wrapper: %s".formatted(wrapper.getAbsolutePath()));
            return wrapper.getAbsolutePath();
        }

        File executable = findExecutable();
        if (executable != null && executable.isFile()) {
            console.verbose("Executable: %s".formatted(executable.getAbsolutePath()));
            return executable.getAbsolutePath();
        }

        throw new CliException("Cannot find any wrapper or executable to run the detected build tool: %s".formatted(getBuildTool()));
    }

    protected void call(List<String> command) {
        call(command, Map.of());
    }

    protected void call(List<String> command, Map<String, String> environment) {
        int exitCode = ProcessExecutor.execute(console, projectPath, command, environment);
        if (exitCode != 0) {
            throw new CliException("Build process failed with exit code %d".formatted(exitCode));
        }
    }

}
