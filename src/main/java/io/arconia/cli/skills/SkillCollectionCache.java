package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliDirectories;
import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The local copies of the registered skill collections, one file for each collection
 * in the cache directory of the CLI (see {@link CliDirectories}).
 */
public final class SkillCollectionCache {

    private SkillCollectionCache() {}

    public static void save(String collectionName, SkillCollection collection) throws IOException {
        Assert.notNull(collection, "collection cannot be null");
        Path path = cacheFile(collectionName);
        Files.createDirectories(path.getParent());
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(collection) + "\n");
    }

    @Nullable
    public static SkillCollection load(String collectionName) throws IOException {
        Path path = cacheFile(collectionName);
        if (!Files.exists(path)) {
            return null;
        }
        return JsonParser.fromJsonFile(path, SkillCollection.class);
    }

    public static void delete(String collectionName) throws IOException {
        Files.deleteIfExists(cacheFile(collectionName));
    }

    public static Path cacheFile(String collectionName) {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");
        return IoUtils.resolveNamedFile(CliDirectories.cache("skills"), collectionName, ".json");
    }

}
