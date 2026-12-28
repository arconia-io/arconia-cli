package io.arconia.cli.command.development;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.project.ProjectCreateArguments;
import io.arconia.cli.project.ProjectCreator;
import io.arconia.cli.utils.IoUtils;

/**
 * Creates a new Java project from a template.
 */
@CommandDefinition(
    name = "create",
    description = "Create a new Java project from a template.",
    helpGroup = "Development",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class CreateCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "The name of the project to create. It is also the name of the directory created for it")
    public String name;

    @Option(name = "template", required = true, description = "The project template to use (e.g. 'ghcr.io/arconia-io/arconia-templates/server-http' or 'server-http')")
    public String template;

    @Option(name = "group", defaultValue = "com.example", description = "The group ID for the project")
    @Nullable
    public String group;

    @Option(name = "description", description = "The description for the project")
    @Nullable
    public String description;

    @Option(name = "package-name", description = "The package name for the project")
    @Nullable
    public String packageName;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The path where the project will be created. Defaults to the current working directory")
    @Nullable
    public String path;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        try {
            IoUtils.requireSimpleName(name, "project name");
        }
        catch (IllegalArgumentException ex) {
            throw new CliUsageException(ex.getMessage());
        }

        Path projectDirectory = IoUtils.getProjectPath(path).resolve(name);
        if (Files.exists(projectDirectory, LinkOption.NOFOLLOW_LINKS)) {
            throw new CliException("'%s' already exists. Choose a different name or path.".formatted(projectDirectory));
        }

        var projectCreator = new ProjectCreator(ArtifactRegistry.create(registryOptions), console);
        var arguments = ProjectCreateArguments.builder()
                .name(name)
                .group(group)
                .description(description)
                .packageName(packageName)
                .build();
        projectCreator.create(arguments, template, IoUtils.getProjectPath(path));
    }

}
