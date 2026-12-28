package io.arconia.cli.command.development;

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

    @Option(name = "name", description = "The name of the project to create")
    @Nullable
    public String name;

    @Option(name = "template", description = "The project template to use (e.g. 'ghcr.io/arconia-io/arconia-templates/server-http' or 'server-http')")
    @Nullable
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
