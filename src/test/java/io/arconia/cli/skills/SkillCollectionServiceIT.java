package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;
import io.arconia.cli.skills.SkillCollectionRegistry.CollectionEntry;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link SkillCollectionService}. Skills and collections are published
 * to the same repository, as a registry requires an index to reference manifests of its own repository.
 */
class SkillCollectionServiceIT extends OciIntegrationTests {

    @TempDir
    Path tempDir;

    private SkillCollectionService service;
    private Registry registry;
    private String registryUrl;
    private TestConsole console;

    @BeforeEach
    void setUp() {
        System.setProperty("arconia.config.home", tempDir.resolve("config").toString());
        System.setProperty("arconia.cache.home", tempDir.resolve("cache").toString());

        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder().withRegistry(registryUrl).withInsecure(true).withSkipTlsVerify(true).build();
        console = new TestConsole();
        service = new SkillCollectionService(registry, console);
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("arconia.config.home");
        System.clearProperty("arconia.cache.home");
    }

    @Test
    void addCollectionRegistersItAndKeepsALocalCopy() throws IOException {
        String ref = pushCollection("add", "1.0.0");

        service.addCollection("acme", ref);

        CollectionEntry entry = SkillCollectionRegistry.load().find("acme");
        assertThat(entry.ref()).isEqualTo(ref);
        assertThat(entry.digest()).startsWith("sha256:");
        assertThat(entry.lastFetchedAt()).isCloseTo(Instant.now(), org.assertj.core.api.Assertions.within(1, ChronoUnit.MINUTES));
        assertThat(SkillCollectionCache.load("acme").skills()).extracting(SkillCollection.Skill::name).containsExactly("pull-request");
        assertThat(console.out()).contains("Registered collection 'acme'");
    }

    @Test
    void addCollectionRejectsWhatIsNotACollection() throws IOException {
        ArtifactEntry skill = pushSkill("not-a-collection", "1.0.0");
        ContainerRef plainIndex = ContainerRef.parse(repository("not-a-collection")).withTag("plain");
        registry.pushIndex(plainIndex, Index.fromManifests(List.of()));

        assertThatThrownBy(() -> service.addCollection("wrong", skill.ref()))
                .isInstanceOf(CliException.class).hasMessageContaining("as a skills collection");
        assertThatThrownBy(() -> service.addCollection("wrong", plainIndex.toString()))
                .isInstanceOf(CliException.class).hasMessageContaining("is not a skills collection");
        assertThat(SkillCollectionRegistry.load().collections()).isEmpty();
        assertThat(SkillCollectionCache.load("wrong")).isNull();
    }

    @Test
    void removeCollectionDeletesItAndFailsWhenNotRegistered() throws IOException {
        service.addCollection("acme", pushCollection("remove", "1.0.0"));

        service.removeCollection("acme");

        assertThat(SkillCollectionRegistry.load().collections()).isEmpty();
        assertThat(SkillCollectionCache.load("acme")).isNull();
        assertThatThrownBy(() -> service.removeCollection("acme"))
                .isInstanceOf(CliException.class).hasMessageContaining("No collection named 'acme' is registered");
    }

    @Test
    void updateCollectionMovesFromVersionToNewestStableVersion() throws IOException {
        String first = pushCollection("update", "1.0.0");
        service.addCollection("acme", first);
        pushCollection("update", "1.1.0");
        pushCollection("update", "2.0.0-rc.1");

        service.updateCollection("acme");

        assertThat(SkillCollectionRegistry.load().find("acme").ref()).isEqualTo(repository("update") + ":1.1.0");
        assertThat(SkillCollectionCache.load("acme").collectionVersion()).isEqualTo("1.1.0");
        assertThat(console.out()).contains("Collection 'acme' updated from 1.0.0 to 1.1.0.");

        service.updateCollection("acme");

        assertThat(console.out()).contains("Collection 'acme' (1.1.0) is up to date.");
    }

    @Test
    void updateAllCollectionsContinuesAfterAFailure() throws IOException {
        service.addCollection("good", pushCollection("update-all", "1.0.0"));
        SkillCollectionRegistry.load()
                .with(new CollectionEntry("gone", "%s/collections/does-not-exist:latest".formatted(registryUrl), null, null))
                .with(SkillCollectionRegistry.load().find("good"))
                .save();
        SkillCollectionCache.delete("good");

        assertThatThrownBy(() -> service.updateAllCollections())
                .isInstanceOf(CliException.class)
                .hasMessage("Could not update 1 of 2 collections: gone");

        assertThat(console.err()).contains("Cannot update collection 'gone'");
        assertThat(SkillCollectionCache.load("good")).isNotNull();
    }

    @Test
    void listCollectionUsesTheLocalCopyWhileItIsRecent() throws IOException {
        String ref = pushCollection("list-recent", "1.0.0");
        service.addCollection("acme", ref);
        SkillCollectionCache.save("acme", new SkillCollection("acme", "1.0.0", "From the local copy", List.of()));

        service.listCollection("acme");

        assertThat(console.out()).contains("From the local copy");
    }

    @Test
    void listCollectionFetchesAgainWhenTheLocalCopyIsOldOrMissing() throws IOException {
        String ref = pushCollection("list-old", "1.0.0");
        service.addCollection("acme", ref);
        SkillCollectionCache.save("acme", new SkillCollection("acme", "1.0.0", "From the local copy", List.of()));
        CollectionEntry entry = SkillCollectionRegistry.load().find("acme");
        Instant longAgo = Instant.now().minus(3, ChronoUnit.DAYS);
        new SkillCollectionRegistry(List.of(new CollectionEntry(entry.name(), entry.ref(), entry.digest(), longAgo))).save();

        service.listCollection("acme");

        assertThat(console.out()).doesNotContain("From the local copy").contains("pull-request");
        assertThat(SkillCollectionRegistry.load().find("acme").lastFetchedAt()).isAfter(longAgo);

        SkillCollectionCache.delete("acme");
        service.listCollection("acme");

        assertThat(SkillCollectionCache.load("acme")).isNotNull();
    }

    @Test
    void listCollectionFallsBackToAnOldLocalCopyWhenItCannotBeFetched() throws IOException {
        SkillCollectionCache.save("gone", new SkillCollection("gone", "1.0.0", "From the local copy", List.of()));
        new SkillCollectionRegistry(List.of(new CollectionEntry("gone", "%s/collections/does-not-exist:latest".formatted(registryUrl),
                "sha256:0", Instant.now().minus(3, ChronoUnit.DAYS)))).save();

        service.listCollection("gone");

        assertThat(console.out()).contains("From the local copy");
        assertThat(console.err()).contains("Cannot refresh collection 'gone', using its local copy");
    }

    @Test
    void listCollectionFromRefDoesNotRegisterAnything() throws IOException {
        service.listCollectionFromRef(pushCollection("list-ref", "1.0.0"));

        assertThat(console.out()).contains("list-ref (v1.0.0)", "pull-request");
        assertThat(SkillCollectionRegistry.registryPath()).doesNotExist();
    }

    @Test
    void findSkillReturnsTheSkillWithItsDigestEvenWithoutLocalCopy() throws IOException {
        service.addCollection("acme", pushCollection("find", "1.0.0"));
        SkillCollectionCache.delete("acme");

        SkillCollectionService.SkillMatch match = service.findSkill("pull-request", null);

        assertThat(match.collectionName()).isEqualTo("acme");
        assertThat(match.skill().installRef()).isEqualTo("%s:1.0.0@%s".formatted(repository("find"), match.skill().digest()));
    }

    @Test
    void findSkillFailsWhenNotFoundOrAmbiguous() throws IOException {
        assertThatThrownBy(() -> service.findSkill("pull-request", null))
                .isInstanceOf(CliException.class).hasMessageContaining("No collections registered");

        service.addCollection("one", pushCollection("ambiguous-one", "1.0.0"));
        service.addCollection("two", pushCollection("ambiguous-two", "1.0.0"));

        assertThatThrownBy(() -> service.findSkill("pull-request", null))
                .isInstanceOf(CliException.class).hasMessageContaining("found in multiple collections: one, two");
        assertThatThrownBy(() -> service.findSkill("unknown", "one"))
                .isInstanceOf(CliException.class).hasMessageContaining("Skill 'unknown' not found in collection 'one'");
        assertThatThrownBy(() -> service.findSkill("pull-request", "three"))
                .isInstanceOf(CliException.class).hasMessageContaining("No collection named 'three' is registered");
        assertThat(service.findSkill("pull-request", "two").collectionName()).isEqualTo("two");
    }

    private String pushCollection(String namespace, String tag) throws IOException {
        ArtifactEntry skill = pushSkill(namespace, "1.0.0");
        ContainerRef ref = ContainerRef.parse(repository(namespace)).withTag(tag);
        new SkillCollectionPublisher(registry, new TestConsole()).publish(new SkillCollectionPushArguments(
                ref, namespace, null, List.of(), Map.of(), null, List.of(skill.ref()), null));
        return ref.toString();
    }

    private ArtifactEntry pushSkill(String namespace, String tag) throws IOException {
        Path directory = Files.createDirectories(Files.createTempDirectory(tempDir, "skill").resolve("pull-request"));
        Files.writeString(directory.resolve("SKILL.md"), """
                ---
                name: pull-request
                description: The pull-request skill.
                ---
                # pull-request
                """);
        return new SkillPublisher(registry, new TestConsole())
                .publish(directory, ContainerRef.parse(repository(namespace)).withTag(tag), List.of(), Map.of(), null)
                .artifacts().getFirst();
    }

    private String repository(String namespace) {
        return "%s/collections/%s/pull-request".formatted(registryUrl, namespace);
    }

}
