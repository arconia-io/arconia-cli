package io.arconia.cli.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.springframework.util.Assert;

/**
 * Executes external processes on behalf of the CLI.
 */
public final class ProcessExecutor {

    private ProcessExecutor() {}

    /**
     * Runs the given command in the given directory and waits for it to finish.
     * <p>
     * The process uses the standard streams of the CLI, so that its output is shown
     * as it is produced and it can read from the terminal. If the CLI is terminated
     * while the process is running, the process is terminated as well.
     *
     * @param console where to report the command being run, when verbose output is requested
     * @param directory the working directory of the process
     * @param command the command and its arguments
     * @param environment variables to set for the process, in addition to the ones of the CLI
     * @return the exit code of the process
     */
    public static int execute(CliConsole console, Path directory, List<String> command, Map<String, String> environment) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(directory, "directory cannot be null");
        Assert.notEmpty(command, "command cannot be null or empty");
        Assert.notNull(environment, "environment cannot be null");

        console.verbose("Executing: %s".formatted(String.join(" ", command)), "Path: %s".formatted(directory));

        ProcessBuilder processBuilder = new ProcessBuilder(command).inheritIO().directory(directory.toFile());
        processBuilder.environment().putAll(environment);

        Process process;
        try {
            process = processBuilder.start();
        }
        catch (IOException ex) {
            throw new CliException("Cannot run '%s': %s".formatted(command.getFirst(), ex.getMessage()), ex);
        }

        Thread terminateWithCli = new Thread(process::destroy);
        Runtime.getRuntime().addShutdownHook(terminateWithCli);
        try {
            return process.waitFor();
        }
        catch (InterruptedException ex) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new CliException("Process was interrupted", ex);
        }
        finally {
            try {
                Runtime.getRuntime().removeShutdownHook(terminateWithCli);
            }
            catch (IllegalStateException ex) {
                // The CLI is already shutting down: the hook takes care of the process.
            }
        }
    }

}
