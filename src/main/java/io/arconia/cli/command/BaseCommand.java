package io.arconia.cli.command;

import java.util.ArrayDeque;
import java.util.function.Supplier;

import land.oras.exception.OrasException;
import org.aesh.command.Command;
import org.aesh.command.CommandDefinition;
import org.aesh.command.CommandResult;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Mixin;

import io.arconia.cli.command.options.GlobalOptions;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.core.DebugLogging;
import io.arconia.cli.core.TerminalConsole;

/**
 * Base class for all the commands of the CLI.
 * <p>
 * It provides the options available to every command and reports failures
 * consistently: a one-line error on the standard error, the full details when
 * verbose output is requested, and a non-zero exit code (2 when the command was
 * invoked incorrectly, 1 for any other failure).
 */
public abstract class BaseCommand implements Command<CommandInvocation> {

    static final String ISSUES_URL = "https://github.com/arconia-io/arconia-cli/issues";

    @Mixin
    public GlobalOptions globalOptions;

    @Override
    public final CommandResult execute(CommandInvocation invocation) throws InterruptedException {
        var console = TerminalConsole.system(globalOptions.isVerbose());
        if (globalOptions.isDebug()) {
            DebugLogging.enable();
        }

        try {
            run(console, invocation);
            return CommandResult.SUCCESS;
        }
        catch (InterruptedException ex) {
            throw ex;
        }
        catch (CliUsageException ex) {
            console.error(ex.getMessage());
            console.hint("Try '%s --help' for more information.".formatted(commandLine()));
            return CommandResult.USAGE_ERROR;
        }
        catch (CliException ex) {
            console.error(ex.getMessage() != null ? ex.getMessage() : "The command failed");
            if (ex.getCause() != null) {
                reportDetails(console, ex);
            }
            return CommandResult.FAILURE;
        }
        catch (OrasException ex) {
            console.error(describe(ex));
            reportDetails(console, ex);
            return CommandResult.FAILURE;
        }
        catch (IllegalArgumentException ex) {
            // Invalid input detected by the application logic (e.g. a malformed reference or file).
            console.error(ex.getMessage() != null ? ex.getMessage() : "The command received an invalid value");
            reportDetails(console, ex);
            return CommandResult.FAILURE;
        }
        catch (Exception ex) {
            console.error("Unexpected error: %s".formatted(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getName()));
            reportDetails(console, ex);
            console.hint("If the problem persists, please report it at %s".formatted(ISSUES_URL));
            return CommandResult.FAILURE;
        }
    }

    /**
     * Runs the command.
     *
     * @param console where to report progress and results
     * @param invocation the Aesh invocation of the command
     */
    protected abstract void run(CliConsole console, CommandInvocation invocation) throws Exception;

    /**
     * Runs a check on the values given to the command, reporting a failure as a usage error.
     *
     * @param check the check, which fails with an {@link IllegalArgumentException} when a value is not valid
     * @return the result of the check
     * @throws CliUsageException if the check fails
     */
    protected static <T> T checkUsage(Supplier<T> check) {
        try {
            return check.get();
        }
        catch (IllegalArgumentException ex) {
            throw new CliUsageException(ex.getMessage());
        }
    }

    /**
     * Asks the user to confirm an action.
     * <p>
     * It fails when the command is not running in a terminal, since nobody could answer.
     * Commands asking for confirmation should offer an option to skip it.
     *
     * @return whether the user confirmed
     */
    protected boolean confirm(CommandInvocation invocation, String question) throws InterruptedException {
        if (System.console() == null) {
            throw new CliException("Cannot ask for confirmation because the command is not running in a terminal. Use --yes to skip the confirmation.");
        }
        return invocation.confirm(question, false);
    }

    /**
     * The full command line identifying this command (e.g. "arconia template push").
     */
    private String commandLine() {
        var names = new ArrayDeque<String>();
        collectNames(getClass(), ArconiaCommand.class, names);
        if (names.isEmpty()) {
            names.add(getClass().getAnnotation(CommandDefinition.class).name());
        }
        return String.join(" ", names);
    }

    private static boolean collectNames(Class<?> target, Class<?> current, ArrayDeque<String> names) {
        CommandDefinition definition = current.getAnnotation(CommandDefinition.class);
        names.addLast(definition.name());
        if (current.equals(target)) {
            return true;
        }
        for (Class<?> child : definition.groupCommands()) {
            if (collectNames(target, child, names)) {
                return true;
            }
        }
        names.removeLast();
        return false;
    }

    /**
     * Describes a failed request to an OCI registry in terms of what the user can do about it.
     */
    private static String describe(OrasException ex) {
        // The registry client reports a missing HTTP response (e.g. the registry cannot be reached) without a valid status.
        Integer statusCode = ex.getStatusCode();
        if (statusCode == null || statusCode <= 0) {
            return ArtifactRegistry.isConnectionFailure(ex)
                    ? "Cannot reach the OCI registry: %s. Check the registry address and your network connection.".formatted(ex.getMessage())
                    : "The OCI registry returned something unexpected: %s".formatted(ex.getMessage());
        }
        return switch (statusCode) {
            case 401, 403 -> "The OCI registry denied access (HTTP %d). Check that you are logged in to the registry and allowed to access the artifact."
                    .formatted(statusCode);
            case 404 -> "The OCI registry could not find the requested artifact (HTTP 404). Check the reference and its tag.";
            default -> "The request to the OCI registry failed (HTTP %d): %s".formatted(statusCode, ex.getMessage());
        };
    }

    private void reportDetails(TerminalConsole console, Exception ex) {
        if (console.isVerbose()) {
            console.stackTrace(ex);
        }
        else {
            console.hint("Run the command again with --verbose for more details.");
        }
    }

}
