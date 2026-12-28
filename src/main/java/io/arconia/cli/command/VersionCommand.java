package io.arconia.cli.command;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliVersion;

/**
 * Shows the version of the CLI.
 */
@CommandDefinition(
    name = "version",
    description = "Display version information about the Arconia CLI.",
    generateHelp = true
)
public class VersionCommand extends BaseCommand {

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        console.info("%s version: %s".formatted(ArconiaCommand.NAME, CliVersion.VALUE));
    }

}
