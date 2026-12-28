package io.arconia.cli.command;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.development.BuildCommand;
import io.arconia.cli.command.development.CreateCommand;
import io.arconia.cli.command.development.DevCommand;
import io.arconia.cli.command.development.TestCommand;
import io.arconia.cli.command.image.ImageCommand;
import io.arconia.cli.command.rewrite.RewriteCommand;
import io.arconia.cli.command.skills.SkillsCommand;
import io.arconia.cli.command.template.TemplateCommand;
import io.arconia.cli.command.update.UpdateCommand;
import io.arconia.cli.core.CliVersion;

/**
 * The root command of the Arconia CLI.
 */
@CommandDefinition(
    name = ArconiaCommand.NAME,
    description = "Develop, build, and maintain Java applications with Arconia.",
    generateHelp = true,
    version = CliVersion.VALUE,
    groupCommands = {
        CreateCommand.class,
        DevCommand.class,
        BuildCommand.class,
        TestCommand.class,
        ImageCommand.class,
        UpdateCommand.class,
        RewriteCommand.class,
        TemplateCommand.class,
        SkillsCommand.class,
        HelpCommand.class,
        VersionCommand.class
    }
)
public class ArconiaCommand extends BaseGroupCommand {

    public static final String NAME = "arconia";

}
