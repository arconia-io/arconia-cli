package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliDirectories;
import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The skill collections registered on this machine, stored in {@code collections.json}
 * in the configuration directory of the CLI (see {@link CliDirectories}).
 * <p>
 * A registry is immutable: changes return a new one, which is written with {@link #save()}.
 *
 * @param collections the registered collections
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SkillCollectionRegistry(List<CollectionEntry> collections) {

    public static final String FILENAME = "collections.json";

    public SkillCollectionRegistry {
        collections = collections != null ? List.copyOf(collections) : List.of();
    }

    /**
     * A registered collection.
     *
     * @param name the alias the collection is registered with
     * @param ref the OCI reference of the collection
     * @param digest the digest of the collection when it was last fetched
     * @param lastFetchedAt when the collection was last fetched
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CollectionEntry(
            String name,
            String ref,
            @Nullable String digest,
            @Nullable Instant lastFetchedAt
    ) {

        public CollectionEntry {
            Assert.hasText(name, "name cannot be null or empty");
            Assert.hasText(ref, "ref cannot be null or empty");
        }

    }

    /**
     * Loads the registry, which is empty if nothing was registered yet.
     */
    public static SkillCollectionRegistry load() throws IOException {
        Path path = registryPath();
        if (!Files.exists(path)) {
            return new SkillCollectionRegistry(List.of());
        }
        return JsonParser.fromJsonFile(path, SkillCollectionRegistry.class);
    }

    public void save() throws IOException {
        Path path = registryPath();
        Files.createDirectories(path.getParent());
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    @Nullable
    public CollectionEntry find(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return collections.stream().filter(collection -> collection.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * Returns a registry with the given collection, replacing the one registered with the same name.
     */
    public SkillCollectionRegistry with(CollectionEntry entry) {
        Assert.notNull(entry, "entry cannot be null");
        List<CollectionEntry> updated = new ArrayList<>(collections);
        int position = updated.indexOf(find(entry.name()));
        if (position >= 0) {
            updated.set(position, entry);
        }
        else {
            updated.add(entry);
        }
        return new SkillCollectionRegistry(updated);
    }

    /**
     * Returns a registry without the collection registered with the given name.
     */
    public SkillCollectionRegistry without(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return new SkillCollectionRegistry(collections.stream().filter(collection -> !collection.name().equals(name)).toList());
    }

    public static Path registryPath() {
        return CliDirectories.config("skills").resolve(FILENAME);
    }

}
