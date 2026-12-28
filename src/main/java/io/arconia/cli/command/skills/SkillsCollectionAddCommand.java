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
import io.arconia.cli.utils.IoUtils;

/**
 * Registers a collection of agent skills and fetches its contents into the local cache.
 */
@CommandDefinition(
    name = "add",
    description = "Register a collection and fetch its contents into the local cache.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsCollectionAddCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "A short alias for the collection (e.g. arconia)")
    public String collectionName;

    @Option(name = "ref", required = true, description = "The OCI artifact reference for the collection (e.g. ghcr.io/org/skills-collection:latest)")
    public String collectionRef;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        checkUsage(() -> IoUtils.requireSimpleName(collectionName, "collection name"));
        new SkillCollectionService(ArtifactRegistry.create(registryOptions), console).addCollection(collectionName, collectionRef);
    }

}
