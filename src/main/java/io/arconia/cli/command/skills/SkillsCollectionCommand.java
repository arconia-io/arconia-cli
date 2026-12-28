package io.arconia.cli.command.skills;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with collections of agent skills.
 */
@CommandDefinition(
    name = "collection",
    description = "Manage agent skills collections.",
    generateHelp = true,
    groupCommands = {
        SkillsCollectionAddCommand.class,
        SkillsCollectionListCommand.class,
        SkillsCollectionUpdateCommand.class,
        SkillsCollectionRemoveCommand.class,
        SkillsCollectionPushCommand.class
    }
)
public class SkillsCollectionCommand extends BaseGroupCommand {}
