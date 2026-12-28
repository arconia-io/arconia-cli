package io.arconia.cli.command.rewrite;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with OpenRewrite recipes.
 */
@CommandDefinition(
    name = "rewrite",
    helpGroup = "Maintenance",
    description = "Discover and run OpenRewrite recipes to migrate or refactor a Java application.",
    generateHelp = true,
    groupCommands = {
        RewriteRunCommand.class,
        RewriteDiscoverCommand.class
    }
)
public class RewriteCommand extends BaseGroupCommand {}
