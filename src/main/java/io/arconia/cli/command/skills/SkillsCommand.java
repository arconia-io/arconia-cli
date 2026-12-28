package io.arconia.cli.command.skills;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with agent skills.
 */
@CommandDefinition(
    name = "skills",
    helpGroup = "Templates and skills",
    description = "Manage and publish agent skills.",
    generateHelp = true,
    groupCommands = {
        SkillsAddCommand.class,
        SkillsInstallCommand.class,
        SkillsListCommand.class,
        SkillsRemoveCommand.class,
        SkillsUpdateCommand.class,
        SkillsPushCommand.class,
        SkillsCollectionCommand.class
    }
)
public class SkillsCommand extends BaseGroupCommand {}
