package io.arconia.cli.command;

import java.util.List;

import org.aesh.AeshRuntimeRunner.AnsiMode;
import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Arguments;
import org.aesh.command.option.CompletionFallback;
import org.aesh.terminal.utils.Parser;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;

/**
 * Shows the help for the CLI or for one of its commands.
 */
@CommandDefinition(
    name = "help",
    description = "Display help information about the Arconia CLI or one of its commands.",
    generateHelp = true
)
public class HelpCommand extends BaseCommand {

    @Arguments(paramLabel = "command", completeFallback = CompletionFallback.NONE,
               description = "The command to show help for (e.g. 'build')")
    @Nullable
    public List<String> command;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        String commandLine = ArconiaCommand.NAME;
        if (command != null && !command.isEmpty()) {
            commandLine += " " + String.join(" ", command);
        }

        String help = invocation.getHelpInfo(commandLine);
        // Aesh returns a message instead of the help when it cannot find the command.
        if (help == null || !help.contains("Usage:")) {
            throw new CliException("Unknown command '%s'. Run '%s --help' to see the available commands."
                    .formatted(commandLine, ArconiaCommand.NAME));
        }
        console.info((AnsiMode.AUTO.resolve() ? help : Parser.stripAwayAnsiCodes(help)).stripTrailing());
    }

}
