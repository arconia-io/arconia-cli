package io.arconia.cli.command.image;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to work with container images.
 */
@CommandDefinition(
    name = "image",
    helpGroup = "Container images",
    description = "Build and manage container images for Spring Boot applications.",
    generateHelp = true,
    groupCommands = {
        ImageBuildCommand.class
    }
)
public class ImageCommand extends BaseGroupCommand {}
