package io.arconia.cli.command.skills;


import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.skills.SkillCollectionService;

/**
 * Removes a collection of agent skills from the CLI configuration.
 */
@CommandDefinition(
    name = "remove",
    aliases = "rm",
    description = "Remove a collection from the local Arconia CLI configuration.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsCollectionRemoveCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "The alias of the collection to remove")
    public String collectionName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        new SkillCollectionService(ArtifactRegistry.create(registryOptions), console).removeCollection(collectionName);
    }

}
