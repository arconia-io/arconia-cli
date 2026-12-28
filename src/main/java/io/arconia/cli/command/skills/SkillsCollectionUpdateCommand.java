package io.arconia.cli.command.skills;


import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.skills.SkillCollectionService;

/**
 * Updates the registered collections of agent skills to their newest versions.
 */
@CommandDefinition(
    name = "update",
    aliases = "upgrade",
    description = "Check for newer versions of registered collections and update them.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsCollectionUpdateCommand extends BaseCommand {

    @Option(name = "name", description = "The alias of the collection to update. If not set, all registered collections are updated")
    @Nullable
    public String collectionName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        var collectionService = new SkillCollectionService(ArtifactRegistry.create(registryOptions), console);
        if (StringUtils.hasText(collectionName)) {
            collectionService.updateCollection(collectionName);
        }
        else {
            collectionService.updateAllCollections();
        }
    }

}
