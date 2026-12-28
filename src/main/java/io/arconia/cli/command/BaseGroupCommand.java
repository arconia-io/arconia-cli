package io.arconia.cli.command;

import org.aesh.AeshRuntimeRunner.AnsiMode;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.terminal.utils.Parser;

import io.arconia.cli.core.CliConsole;

/**
 * Base class for the commands that only group other commands.
 * When run without a subcommand, they show their help.
 */
public abstract class BaseGroupCommand extends BaseCommand {

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        String help = invocation.getHelpInfo();
        // Aesh keeps the colors in the help requested from within a command, even when the output is redirected.
        console.info((AnsiMode.AUTO.resolve() ? help : Parser.stripAwayAnsiCodes(help)).stripTrailing());
    }

}
