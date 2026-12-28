package io.arconia.cli.skills;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Registry;
import land.oras.exception.OrasException;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillCollectionRegistry.CollectionEntry;
import io.arconia.cli.utils.OciUtils;
import io.arconia.cli.utils.SemverUtils;

/**
 * Manages the skill collections registered on this machine: the registry listing them
 * and the local copy of each collection.
 * <p>
 * The local copy of a collection is used for a day. After that it is fetched again
 * the next time the collection is needed; if that fails, the local copy is still used.
 */
public final class SkillCollectionService {

    static final Duration LOCAL_COPY_LIFETIME = Duration.ofHours(24);

    private static final List<String> SKILL_TABLE_HEADERS = List.of("NAME", "VERSION", "DESCRIPTION");

    private final Registry registry;
    private final CliConsole console;

    public SkillCollectionService(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * A skill found in a registered collection.
     */
    public record SkillMatch(String collectionName, SkillCollection.Skill skill) {}

    private record Fetched(CollectionEntry entry, SkillCollection collection) {}

    /**
     * Registers a collection, replacing the one registered with the same name.
     */
    public void addCollection(String collectionName, String collectionRef) throws IOException {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");
        Assert.hasText(collectionRef, "collectionRef cannot be null or empty");

        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        boolean existed = collections.find(collectionName) != null;
        Fetched fetched = fetch(collectionName, collectionRef);
        collections.with(fetched.entry()).save();

        console.info("%s collection '%s' (%s)".formatted(existed ? "Updated" : "Registered", collectionName, collectionRef));
        console.info("Skills: %d".formatted(fetched.collection().skills().size()));
        console.verbose("Config: %s".formatted(SkillCollectionRegistry.registryPath()));
        console.verbose("Cache: %s".formatted(SkillCollectionCache.cacheFile(collectionName)));
    }

    public void removeCollection(String collectionName) throws IOException {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");

        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        CollectionEntry entry = require(collections, collectionName);
        SkillCollectionCache.delete(collectionName);
        collections.without(collectionName).save();

        console.info("Removed collection '%s' (%s).".formatted(entry.name(), entry.ref()));
    }

    /**
     * Fetches the given collection again. A collection registered with a version moves to the newest stable version.
     */
    public void updateCollection(String collectionName) throws IOException {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");

        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        collections.with(update(require(collections, collectionName))).save();
    }

    /**
     * Fetches every registered collection again. A collection that cannot be updated does not stop the others.
     */
    public void updateAllCollections() throws IOException {
        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        if (collections.collections().isEmpty()) {
            console.info("No collections registered. Run 'arconia skills collection add' to register one.");
            return;
        }

        List<String> failed = new ArrayList<>();
        for (CollectionEntry entry : collections.collections()) {
            try {
                collections = collections.with(update(entry));
            }
            catch (IOException | RuntimeException ex) {
                console.warn("Cannot update collection '%s': %s".formatted(entry.name(), ex.getMessage()));
                failed.add(entry.name());
            }
        }
        collections.save();

        if (!failed.isEmpty()) {
            throw new CliException("Could not update %d of %d collections: %s".formatted(
                    failed.size(), collections.collections().size(), String.join(", ", failed)));
        }
    }

    /**
     * Prints the skills of the collection at the given reference, registered or not.
     */
    public void listCollectionFromRef(String collectionRef) throws IOException {
        Assert.hasText(collectionRef, "collectionRef cannot be null or empty");
        print(SkillCollection.fromIndex(fetchIndex(collectionRef), collectionRef));
    }

    /**
     * Prints the skills of the given registered collection.
     */
    public void listCollection(String collectionName) throws IOException {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");

        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        Fetched current = current(require(collections, collectionName));
        saveIfChanged(collections, collections.with(current.entry()));
        print(current.collection());
    }

    /**
     * Prints the skills of every registered collection.
     */
    public void listAllCollections() throws IOException {
        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        if (collections.collections().isEmpty()) {
            console.info("No collections registered. Run 'arconia skills collection add' to register one,",
                    "or 'arconia skills collection list --ref <ref>' to list the skills of a specific collection.");
            return;
        }

        SkillCollectionRegistry updated = collections;
        List<String> failed = new ArrayList<>();
        for (CollectionEntry entry : collections.collections()) {
            try {
                Fetched current = current(entry);
                updated = updated.with(current.entry());
                print(current.collection());
            }
            catch (IOException | RuntimeException ex) {
                console.warn("Cannot list collection '%s' (%s): %s".formatted(entry.name(), entry.ref(), ex.getMessage()));
                failed.add(entry.name());
            }
            console.newLine();
        }
        saveIfChanged(collections, updated);

        if (!failed.isEmpty()) {
            throw new CliException("Could not list %d of %d collections: %s".formatted(
                    failed.size(), collections.collections().size(), String.join(", ", failed)));
        }
    }

    /**
     * Finds a skill by name in the given registered collection, or in all of them.
     *
     * @throws CliException if the skill is not found, or found in several collections
     */
    public SkillMatch findSkill(String skillName, @Nullable String collectionName) throws IOException {
        Assert.hasText(skillName, "skillName cannot be null or empty");

        SkillCollectionRegistry collections = SkillCollectionRegistry.load();
        List<CollectionEntry> toSearch = StringUtils.hasText(collectionName)
                ? List.of(require(collections, collectionName))
                : collections.collections();
        if (toSearch.isEmpty()) {
            throw new CliException("No collections registered. Run 'arconia skills collection add' to register one, or use --ref for a direct OCI reference.");
        }

        SkillCollectionRegistry updated = collections;
        List<SkillMatch> matches = new ArrayList<>();
        for (CollectionEntry entry : toSearch) {
            Fetched current;
            try {
                current = current(entry);
            }
            catch (IOException | RuntimeException ex) {
                console.warn("Cannot read collection '%s' (%s): %s".formatted(entry.name(), entry.ref(), ex.getMessage()));
                continue;
            }
            updated = updated.with(current.entry());
            SkillCollection.Skill skill = current.collection().find(skillName);
            if (skill != null) {
                matches.add(new SkillMatch(entry.name(), skill));
            }
        }
        saveIfChanged(collections, updated);

        if (matches.isEmpty()) {
            throw new CliException("Skill '%s' not found in %s. Run 'arconia skills collection list' to see the available skills.".formatted(
                    skillName, StringUtils.hasText(collectionName) ? "collection '%s'".formatted(collectionName) : "any registered collection"));
        }
        if (matches.size() > 1) {
            throw new CliException("Skill '%s' found in multiple collections: %s. Use --collection <alias> to choose one.".formatted(
                    skillName, String.join(", ", matches.stream().map(SkillMatch::collectionName).toList())));
        }
        return matches.getFirst();
    }

    /**
     * Returns the collection with its local copy, fetching it again if there is none or it is older than a day.
     * If it cannot be fetched, an existing local copy is used.
     */
    private Fetched current(CollectionEntry entry) throws IOException {
        SkillCollection localCopy = SkillCollectionCache.load(entry.name());
        boolean fresh = entry.lastFetchedAt() != null && Instant.now().isBefore(entry.lastFetchedAt().plus(LOCAL_COPY_LIFETIME));
        if (localCopy != null && fresh) {
            console.verbose("Using the local copy of collection '%s' (fetched %s).".formatted(entry.name(), entry.lastFetchedAt()));
            return new Fetched(entry, localCopy);
        }
        try {
            return fetch(entry.name(), entry.ref());
        }
        catch (IOException | RuntimeException ex) {
            if (localCopy == null) {
                throw ex;
            }
            console.warn("Cannot refresh collection '%s', using its local copy%s: %s".formatted(entry.name(),
                    entry.lastFetchedAt() != null ? " from %s".formatted(entry.lastFetchedAt()) : "", ex.getMessage()));
            return new Fetched(entry, localCopy);
        }
    }

    private CollectionEntry update(CollectionEntry entry) throws IOException {
        // A reference with a digest is fixed. Otherwise, a collection registered with a version moves to
        // the newest stable version, and one registered with another tag (e.g. 'latest') follows that tag.
        ContainerRef currentRef = ContainerRef.parse(entry.ref());
        String currentTag = StringUtils.hasText(currentRef.getTag()) ? currentRef.getTag() : OciUtils.DEFAULT_TAG;
        String newRef = entry.ref();
        Optional<String> newerVersion = Optional.empty();
        if (!StringUtils.hasText(currentRef.getDigest())) {
            newerVersion = SemverUtils.findNewerVersion(currentTag, registry.getTags(currentRef).tags());
            if (newerVersion.isPresent()) {
                newRef = "%s/%s:%s".formatted(currentRef.getRegistry(), currentRef.getFullRepository(), newerVersion.get());
            }
        }

        // The registry is saved by the caller, after the collection was fetched.
        CollectionEntry updated = fetch(entry.name(), newRef).entry();

        if (newerVersion.isPresent()) {
            console.info("Collection '%s' updated from %s to %s.".formatted(entry.name(), currentTag, newerVersion.get()));
        }
        else if (updated.digest() != null && updated.digest().equals(entry.digest())) {
            console.info("Collection '%s' (%s) is up to date.".formatted(entry.name(), currentTag));
        }
        else {
            console.info("Collection '%s' (%s) refreshed.".formatted(entry.name(), currentTag));
        }
        return updated;
    }

    private Fetched fetch(String collectionName, String collectionRef) throws IOException {
        Index index = fetchIndex(collectionRef);
        SkillCollection collection = SkillCollection.fromIndex(index, collectionName);
        SkillCollectionCache.save(collectionName, collection);
        return new Fetched(new CollectionEntry(collectionName, collectionRef, index.getDescriptor().getDigest(), Instant.now()), collection);
    }

    private Index fetchIndex(String collectionRef) {
        Index index;
        try {
            index = registry.getIndex(ContainerRef.parse(collectionRef));
        }
        catch (OrasException ex) {
            // Without an HTTP status, the registry answered with something that is not an index (e.g. a skill).
            if ((ex.getStatusCode() == null || ex.getStatusCode() <= 0) && !ArtifactRegistry.isConnectionFailure(ex)) {
                throw new CliException("Cannot read '%s' as a skills collection: %s".formatted(collectionRef, ex.getMessage()), ex);
            }
            throw ex;
        }
        if (!SkillMediaTypes.COLLECTION_ARTIFACT_TYPE.equals(index.getArtifactTypeAsString())) {
            throw new CliException("'%s' is not a skills collection.".formatted(collectionRef));
        }
        return index;
    }

    private void print(SkillCollection collection) {
        console.info(collection.collectionVersion() != null
                ? "%s (v%s)".formatted(collection.collectionName(), collection.collectionVersion())
                : collection.collectionName());
        if (StringUtils.hasText(collection.description())) {
            console.info("   %s".formatted(collection.description()));
        }
        console.newLine();
        if (collection.skills().isEmpty()) {
            console.info("   No skills found in this collection.");
            return;
        }
        console.table(SKILL_TABLE_HEADERS, collection.skills().stream()
                .map(skill -> List.of(skill.name(),
                        skill.version() != null ? skill.version() : "",
                        skill.description() != null ? skill.description() : ""))
                .toList(), 3);
    }

    private static void saveIfChanged(SkillCollectionRegistry before, SkillCollectionRegistry after) throws IOException {
        if (!after.equals(before)) {
            after.save();
        }
    }

    private static CollectionEntry require(SkillCollectionRegistry collections, String collectionName) {
        CollectionEntry entry = collections.find(collectionName);
        if (entry == null) {
            throw new CliException("No collection named '%s' is registered. Run 'arconia skills collection add' to register it.".formatted(collectionName));
        }
        return entry;
    }

}
