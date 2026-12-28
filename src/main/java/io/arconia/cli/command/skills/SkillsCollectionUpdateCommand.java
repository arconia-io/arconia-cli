package io.arconia.cli.command.skills;

import java.io.IOException;
import java.util.List;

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
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillCollectionService;
import io.arconia.cli.skills.SkillCollectionService.CollectionUpdateResult;
import io.arconia.cli.skills.SkillCollectionService.RegisteredCollection;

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
    protected void run(CliConsole console, CommandInvocation invocation) {
        var collectionService = new SkillCollectionService(ArtifactRegistry.create(registryOptions));

        List<String> collectionNames;
        if (StringUtils.hasText(collectionName)) {
            collectionNames = List.of(collectionName);
        }
        else {
            List<RegisteredCollection> collections;
            try {
                collections = collectionService.listRegisteredCollections();
            }
            catch (IOException ex) {
                throw new CliException("Failed to update collections: %s".formatted(ex.getMessage()), ex);
            }
            if (collections.isEmpty()) {
                console.info("No collections registered. Run 'arconia skills collection add' to register one.");
                return;
            }
            collectionNames = collections.stream().map(RegisteredCollection::name).toList();
        }

        int updatedCount = 0;
        int failedCount = 0;
        for (String name : collectionNames) {
            try {
                console.verbose("Checking collection '%s'...".formatted(name));
                switch (collectionService.checkForUpdate(name)) {
                    case CollectionUpdateResult.UpToDate upToDate ->
                        console.info("  %s (%s) is up to date.".formatted(upToDate.name(), upToDate.tag()));
                    case CollectionUpdateResult.NewVersionAvailable newVersion -> {
                        console.info("  Updating collection '%s' from %s to %s...".formatted(
                                newVersion.name(), newVersion.currentTag(), newVersion.newestTag()));
                        collectionService.applyUpdate(newVersion.name(), newVersion.newestRef());
                        console.info("  Updated collection '%s' to %s.".formatted(newVersion.name(), newVersion.newestRef()));
                        updatedCount++;
                    }
                    case CollectionUpdateResult.DigestChanged digestChanged -> {
                        console.info("  Refreshing collection '%s' (%s)...".formatted(digestChanged.name(), digestChanged.tag()));
                        collectionService.applyUpdate(digestChanged.name(), digestChanged.ref());
                        console.info("  Refreshed collection '%s' (%s).".formatted(digestChanged.name(), digestChanged.tag()));
                        updatedCount++;
                    }
                }
            }
            catch (Exception ex) {
                failedCount++;
                console.error("Failed to update collection '%s': %s".formatted(name, ex.getMessage()));
            }
        }

        console.info(updatedCount == 0 ? "No collections were updated." : "Updated %d collection(s).".formatted(updatedCount));
        if (failedCount > 0) {
            throw new CliException("%d collection(s) could not be updated.".formatted(failedCount));
        }
    }

}
