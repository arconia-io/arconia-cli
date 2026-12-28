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
 * Lists the agent skills available in a collection or in all the registered collections.
 */
@CommandDefinition(
    name = "list",
    aliases = "ls",
    description = "List the skills available in a collection. Without options, all registered collections are listed.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsCollectionListCommand extends BaseCommand {

    @Option(name = "ref", exclusiveWith = "name", description = "The OCI artifact reference for the collection to list")
    @Nullable
    public String collectionRef;

    @Option(name = "name", exclusiveWith = "ref", description = "The alias of the registered collection to list")
    @Nullable
    public String collectionName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        var collectionService = new SkillCollectionService(ArtifactRegistry.create(registryOptions), console);
        if (StringUtils.hasText(collectionRef)) {
            collectionService.listCollectionFromRef(collectionRef);
        }
        else if (StringUtils.hasText(collectionName)) {
            collectionService.listCollection(collectionName);
        }
        else {
            collectionService.listAllCollections();
        }
    }

}
