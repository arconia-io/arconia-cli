package io.arconia.cli.command.template;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with project templates.
 */
@CommandDefinition(
    name = "template",
    helpGroup = "Templates and skills",
    description = "Manage and publish project templates.",
    generateHelp = true,
    groupCommands = {
        TemplateInitCommand.class,
        TemplateListCommand.class,
        TemplatePushCommand.class,
        TemplateCatalogCommand.class
    }
)
public class TemplateCommand extends BaseGroupCommand {}
