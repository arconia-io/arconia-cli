package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to update a Java project.
 */
@CommandDefinition(
    name = "update",
    aliases = "upgrade",
    helpGroup = "Maintenance",
    description = "Update project dependencies and build tool versions.",
    generateHelp = true,
    groupCommands = {
        UpdateFrameworkCommand.class,
        UpdateGradleCommand.class,
        UpdateMavenCommand.class,
        UpdateSpringAiCommand.class,
        UpdateSpringBootCommand.class
    }
)
public class UpdateCommand extends BaseGroupCommand {}
