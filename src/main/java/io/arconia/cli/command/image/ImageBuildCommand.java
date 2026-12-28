package io.arconia.cli.command.image;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.command.BaseGroupCommand;

/**
 * Groups the commands to build container images.
 */
@CommandDefinition(
    name = "build",
    description = "Package a Spring Boot application as a container image.",
    generateHelp = true,
    groupCommands = {
        ImageBuildBuildpacksCommand.class,
        ImageBuildDockerfileCommand.class
    }
)
public class ImageBuildCommand extends BaseGroupCommand {}
