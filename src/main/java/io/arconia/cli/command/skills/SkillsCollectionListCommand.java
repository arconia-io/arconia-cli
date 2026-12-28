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
import io.arconia.cli.skills.SkillCollectionService.CollectionFetchResult;
import io.arconia.cli.skills.SkillCollectionService.CollectionView;
import io.arconia.cli.skills.SkillCollectionService.RegisteredCollection;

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

    private static final List<String> TABLE_HEADERS = List.of("NAME", "VERSION", "DESCRIPTION");

    @Option(name = "ref", exclusiveWith = "name", description = "The OCI artifact reference for the collection to list")
    @Nullable
    public String collectionRef;

    @Option(name = "name", exclusiveWith = "ref", description = "The alias of the registered collection to list")
    @Nullable
    public String collectionName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        var collectionService = new SkillCollectionService(ArtifactRegistry.create(registryOptions));

        try {
            if (StringUtils.hasText(collectionRef)) {
                // A direct reference is always fetched from the registry, never from the cache.
                console.verbose("Fetching collection: %s".formatted(collectionRef));
                display(console, collectionService.fetchCollectionFromRef(collectionRef));
            }
            else if (StringUtils.hasText(collectionName)) {
                listRegisteredCollection(console, collectionService, collectionName);
            }
            else {
                listAllRegisteredCollections(console, collectionService);
            }
        }
        catch (IOException ex) {
            throw new CliException("Failed to list collections: %s".formatted(ex.getMessage()), ex);
        }
    }

    private void listAllRegisteredCollections(CliConsole console, SkillCollectionService collectionService) throws IOException {
        List<RegisteredCollection> collections = collectionService.listRegisteredCollections();
        if (collections.isEmpty()) {
            console.info("No collections registered. Run 'arconia skills collection add' to register one,",
                    "or 'arconia skills collection list --ref <ref>' to list the skills of a specific collection.");
            return;
        }

        int failedCount = 0;
        for (RegisteredCollection collection : collections) {
            try {
                listRegisteredCollection(console, collectionService, collection.name());
            }
            catch (Exception ex) {
                failedCount++;
                console.error("Failed to list collection '%s' (%s): %s".formatted(collection.name(), collection.ref(), ex.getMessage()));
            }
            console.newLine();
        }
        if (failedCount > 0) {
            throw new CliException("%d collection(s) could not be listed.".formatted(failedCount));
        }
    }

    private void listRegisteredCollection(CliConsole console, SkillCollectionService collectionService, String name) throws IOException {
        switch (collectionService.getRegisteredCollection(name)) {
            case CollectionFetchResult.Success success -> {
                console.verbose("Using collection '%s' (source: %s).".formatted(name, success.source()));
                display(console, success.view());
            }
            case CollectionFetchResult.Failure failure -> throw new CliException(failure.errorMessage());
        }
    }

    private void display(CliConsole console, CollectionView view) {
        String header = view.collectionName();
        if (view.collectionVersion() != null) {
            header += " (v%s)".formatted(view.collectionVersion());
        }
        console.info(header);
        if (view.description() != null) {
            console.info("   %s".formatted(view.description()));
        }
        console.newLine();

        if (view.skills().isEmpty()) {
            console.info("   No skills found in this collection.");
            return;
        }

        List<List<String>> rows = view.skills().stream()
                .map(skill -> List.of(
                        skill.name(),
                        skill.version() != null ? skill.version() : "",
                        skill.description() != null ? skill.description() : ""))
                .toList();
        console.table(TABLE_HEADERS, rows, 3);
    }

}
