package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import land.oras.Index;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.core.CliDirectories;
import io.arconia.cli.json.JsonParser;
import io.arconia.cli.project.ProjectTemplate;
import io.arconia.cli.utils.IoUtils;

/**
 * The local copies of the registered template catalogs, one file for each catalog
 * in the cache directory of the CLI (see {@link CliDirectories}).
 */
public final class ProjectCatalogCache {

    private ProjectCatalogCache() {}

    public static void save(String catalogName, Index index) throws IOException {
        Assert.notNull(index, "index cannot be null");
        Path path = resolveCacheFileForCatalog(catalogName);
        Files.createDirectories(path.getParent());
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(index) + "\n");
    }

    @Nullable
    public static Index load(String catalogName) throws IOException {
        Path path = resolveCacheFileForCatalog(catalogName);
        if (!Files.exists(path)) {
            return null;
        }
        return JsonParser.fromJsonFile(path, Index.class);
    }

    public static void delete(String catalogName) throws IOException {
        Files.deleteIfExists(resolveCacheFileForCatalog(catalogName));
    }

    /**
     * Returns the templates listed in a catalog. Entries that do not describe a template are left out.
     */
    public static List<ProjectTemplate> templates(Index index) {
        Assert.notNull(index, "index cannot be null");
        return index.getManifests().stream()
                .map(descriptor -> {
                    var annotations = descriptor.getAnnotations();
                    String ref = annotations != null ? annotations.get(ArtifactAnnotations.OCI_REF_NAME) : null;
                    return ref != null ? ProjectTemplate.fromAnnotations(annotations, ref, descriptor.getDigest()) : null;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    public static Path resolveCacheFileForCatalog(String catalogName) {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");
        return IoUtils.resolveNamedFile(CliDirectories.cache("projects"), catalogName, ".json");
    }

}
