package io.arconia.cli.command.template;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with catalogs of project templates.
 */
@CommandDefinition(
    name = "catalog",
    description = "Manage catalogs of project templates.",
    generateHelp = true,
    groupCommands = {
        TemplateCatalogAddCommand.class,
        TemplateCatalogUpdateCommand.class,
        TemplateCatalogRemoveCommand.class,
        TemplateCatalogPushCommand.class
    }
)
public class TemplateCatalogCommand extends BaseGroupCommand {}
