package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.ManifestDescriptor;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link SkillCollectionPublisher}. Skills and collections are published
 * to the same repository, as a registry requires an index to reference manifests of its own repository.
 */
class SkillCollectionPublisherIT extends OciIntegrationTests {

    @TempDir
    Path tempDir;

    private SkillCollectionPublisher publisher;
    private Registry registry;
    private String registryUrl;
    private TestConsole console;

    @BeforeEach
    void setUp() {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder().withRegistry(registryUrl).withInsecure(true).withSkipTlsVerify(true).build();
        console = new TestConsole();
        publisher = new SkillCollectionPublisher(registry, console);
    }

    @Test
    void publishFromReportRecordsEachSkillWithItsDigestAndSize() throws IOException {
        ArtifactEntry skill = pushSkill("recorded", "1.0.0", "first");

        ArtifactPublishReport report = publisher.publish(arguments("recorded", "A test collection", List.of(), saveReport(skill), List.of(), null));

        assertThat(report.artifacts()).singleElement().satisfies(entry -> {
            assertThat(entry.name()).isEqualTo("recorded");
            assertThat(entry.ref()).isEqualTo(collectionRef("recorded").toString());
            assertThat(entry.version()).isEqualTo("9.0.0");
            assertThat(entry.description()).isEqualTo("A test collection");
        });
        Index index = registry.getIndex(collectionRef("recorded"));
        assertThat(index.getArtifactTypeAsString()).isEqualTo(SkillMediaTypes.COLLECTION_ARTIFACT_TYPE);
        assertThat(index.getManifests()).singleElement().satisfies(descriptor -> {
            assertThat(descriptor.getDigest()).isEqualTo(skill.digest());
            assertThat(descriptor.getSize()).isPositive();
            assertThat(descriptor.getArtifactType()).isEqualTo(SkillMediaTypes.SKILL_ARTIFACT_TYPE);
        });
        SkillCollection collection = SkillCollection.fromIndex(index, "fallback");
        assertThat(collection.collectionName()).isEqualTo("recorded");
        assertThat(collection.description()).isEqualTo("A test collection");
        assertThat(collection.skills()).containsExactly(
                new SkillCollection.Skill("pull-request", "1.0.0", "The pull-request skill.", skill.ref(), skill.digest()));
    }

    @Test
    void publishFromReportUsesTheRecordedDigestEvenIfTheTagMoved() throws IOException {
        ArtifactEntry recorded = pushSkill("moved", "1.0.0", "first");
        ArtifactEntry moved = pushSkill("moved", "1.0.0", "second");
        assertThat(moved.digest()).isNotEqualTo(recorded.digest());

        publisher.publish(arguments("moved", null, List.of(), saveReport(recorded), List.of(), null));

        assertThat(registry.getIndex(collectionRef("moved")).getManifests()).extracting(ManifestDescriptor::getDigest)
                .containsExactly(recorded.digest());
    }

    @Test
    void publishFromSkillReferencesAndAdditionalTags() throws IOException {
        ArtifactEntry skill = pushSkill("refs", "1.0.0", "first");
        Path reportFile = tempDir.resolve("collection-report.json");

        ArtifactPublishReport report = publisher.publish(arguments("refs", null, List.of("latest"), null, List.of(skill.ref()), reportFile));

        String digest = report.artifacts().getFirst().digest();
        assertThat(registry.getIndex(collectionRef("refs")).getDescriptor().getDigest()).isEqualTo(digest);
        assertThat(registry.getIndex(collectionRef("refs").withTag("latest")).getDescriptor().getDigest()).isEqualTo(digest);
        assertThat(ArtifactPublishReport.load(reportFile)).isEqualTo(report);
        assertThat(registry.getIndex(collectionRef("refs")).getAnnotations())
                .containsEntry("org.opencontainers.image.description", "Agent Skills Collection");
    }

    @Test
    void publishRejectsTwoSkillsWithTheSameName() throws IOException {
        ArtifactEntry first = pushSkill("duplicates", "1.0.0", "first");
        ArtifactEntry second = pushSkill("duplicates", "2.0.0", "second");

        assertThatThrownBy(() -> publisher.publish(arguments("duplicates", null, List.of(), saveReport(first), List.of(second.ref()), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Two skills are named 'pull-request'");
    }

    @Test
    void publishRejectsAnArtifactThatIsNotASkill() throws IOException {
        ArtifactEntry skill = pushSkill("wrong", "1.0.0", "first");
        publisher.publish(arguments("wrong", null, List.of(), null, List.of(skill.ref()), null));

        // The collection itself is not a skill.
        assertThatThrownBy(() -> publisher.publish(arguments("wrong", null, List.of(), null, List.of(collectionRef("wrong").toString()), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("is not an agent skill");
    }

    @Test
    void publishWithoutSkillsFails() {
        assertThatThrownBy(() -> publisher.publish(arguments("empty", null, List.of(), null, List.of(), null)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("There is no skill to publish");
    }

    private ArtifactEntry pushSkill(String namespace, String tag, String content) throws IOException {
        Path directory = Files.createDirectories(Files.createTempDirectory(tempDir, "skill").resolve("pull-request"));
        Files.writeString(directory.resolve("SKILL.md"), """
                ---
                name: pull-request
                description: The pull-request skill.
                ---
                # pull-request
                """);
        Files.writeString(directory.resolve("content.md"), content);
        return new SkillPublisher(registry, console)
                .publish(directory, ContainerRef.parse(repository(namespace)).withTag(tag), List.of(), Map.of(), null)
                .artifacts().getFirst();
    }

    private Path saveReport(ArtifactEntry... skills) throws IOException {
        Path reportFile = tempDir.resolve("skills-report.json");
        ArtifactPublishReport.of(List.of(skills)).save(reportFile);
        return reportFile;
    }

    private String repository(String namespace) {
        return "%s/collections/%s/pull-request".formatted(registryUrl, namespace);
    }

    private ContainerRef collectionRef(String namespace) {
        return ContainerRef.parse(repository(namespace)).withTag("9.0.0");
    }

    private SkillCollectionPushArguments arguments(String namespace, String description, List<String> additionalTags,
            Path fromReport, List<String> skills, Path reportPath) {
        return new SkillCollectionPushArguments(collectionRef(namespace), namespace, description, additionalTags, Map.of(),
                fromReport, skills, reportPath);
    }

}
