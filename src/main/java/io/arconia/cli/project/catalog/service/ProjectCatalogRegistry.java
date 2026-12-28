package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliDirectories;
import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The template catalogs registered on this machine, stored in {@code catalogs.json}
 * in the configuration directory of the CLI (see {@link CliDirectories}).
 * <p>
 * A registry is immutable: changes return a new one, which is written with {@link #save()}.
 *
 * @param catalogs the registered catalogs
 * @param builtInCatalogDismissed whether the user removed the built-in catalog, so that it is not registered again
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectCatalogRegistry(
        List<CatalogEntry> catalogs,
        @JsonSetter(nulls = Nulls.AS_EMPTY) boolean builtInCatalogDismissed
) {

    public static final String FILENAME = "catalogs.json";

    public ProjectCatalogRegistry {
        catalogs = catalogs != null ? List.copyOf(catalogs) : List.of();
    }

    /**
     * A registered catalog.
     *
     * @param name the name the catalog is registered with
     * @param ref the OCI reference of the catalog
     * @param digest the digest of the catalog when it was last fetched
     * @param lastFetchedAt when the catalog was last fetched
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CatalogEntry(String name, String ref, String digest, Instant lastFetchedAt) {

        public CatalogEntry {
            Assert.hasText(name, "name cannot be null or empty");
            Assert.hasText(ref, "ref cannot be null or empty");
            Assert.hasText(digest, "digest cannot be null or empty");
            Assert.notNull(lastFetchedAt, "lastFetchedAt cannot be null");
        }

    }

    /**
     * Loads the registry, which is empty if nothing was registered yet.
     */
    public static ProjectCatalogRegistry load() throws IOException {
        Path path = registryPath();
        if (!Files.exists(path)) {
            return new ProjectCatalogRegistry(List.of(), false);
        }
        return JsonParser.fromJsonFile(path, ProjectCatalogRegistry.class);
    }

    public void save() throws IOException {
        Path path = registryPath();
        Files.createDirectories(path.getParent());
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    @Nullable
    public CatalogEntry find(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return catalogs.stream().filter(catalog -> catalog.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * Returns a registry with the given catalog, replacing the one registered with the same name.
     */
    public ProjectCatalogRegistry with(CatalogEntry entry) {
        Assert.notNull(entry, "entry cannot be null");
        List<CatalogEntry> updated = new ArrayList<>(catalogs);
        int position = updated.indexOf(find(entry.name()));
        if (position >= 0) {
            updated.set(position, entry);
        }
        else {
            updated.add(entry);
        }
        return new ProjectCatalogRegistry(updated, builtInCatalogDismissed);
    }

    /**
     * Returns a registry without the catalog registered with the given name.
     */
    public ProjectCatalogRegistry without(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return new ProjectCatalogRegistry(catalogs.stream().filter(catalog -> !catalog.name().equals(name)).toList(), builtInCatalogDismissed);
    }

    public ProjectCatalogRegistry withBuiltInCatalogDismissed(boolean dismissed) {
        return new ProjectCatalogRegistry(catalogs, dismissed);
    }

    public static Path registryPath() {
        return CliDirectories.config("projects").resolve(FILENAME);
    }

}
