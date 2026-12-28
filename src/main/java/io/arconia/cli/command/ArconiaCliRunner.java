package io.arconia.cli.command;

import java.util.EnumSet;

import org.aesh.AeshRuntimeRunner;
import org.aesh.AeshRuntimeRunner.UsageErrorMode;
import org.aesh.command.ArgumentsSection;
import org.aesh.command.CommandResult;
import org.aesh.command.HelpFeature;
import org.aesh.command.parser.CommandLineParserException;
import org.aesh.command.validator.OptionValidatorException;

import io.arconia.cli.core.TerminalConsole;

/**
 * Runs the Arconia CLI for the given arguments.
 */
public final class ArconiaCliRunner {

    private ArconiaCliRunner() {}

    /**
     * Runs the command identified by the given arguments.
     *
     * @return the exit code of the process
     */
    public static int run(String... args) {
        try {
            CommandResult result = AeshRuntimeRunner.builder()
                    .usageErrorMode(UsageErrorMode.USAGE)
                    .helpDefaults(EnumSet.of(HelpFeature.SHOW_DEFAULT_VALUES, HelpFeature.DEFAULT_OPTIONS_FIRST))
                    .argumentsSectionDefault(ArgumentsSection.FIRST)
                    .command(ArconiaCommand.class)
                    .args(args)
                    .execute();
            return result != null ? result.getExitCode() : CommandResult.SUCCESS.getExitCode();
        }
        catch (RuntimeException ex) {
            // Aesh wraps the failures happening while it populates a command (e.g. converting an option value).
            Throwable cause = rootCause(ex);
            var console = TerminalConsole.system(false);
            console.error(cause.getMessage() != null ? cause.getMessage() : cause.getClass().getName());
            boolean usageError = cause instanceof OptionValidatorException || cause instanceof CommandLineParserException;
            if (usageError) {
                console.hint("Try '%s --help' for more information.".formatted(ArconiaCommand.NAME));
            }
            return (usageError ? CommandResult.USAGE_ERROR : CommandResult.FAILURE).getExitCode();
        }
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

}
