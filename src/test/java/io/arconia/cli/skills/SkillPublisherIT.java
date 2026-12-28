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
import land.oras.Manifest;
import land.oras.Registry;
import land.oras.exception.OrasException;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link SkillPublisher}.
 */
class SkillPublisherIT extends OciIntegrationTests {

    @TempDir
    Path tempDir;

    private SkillPublisher publisher;
    private Registry registry;
    private String registryUrl;
    private TestConsole console;

    @BeforeEach
    void setUp() {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder().withRegistry(registryUrl).withInsecure(true).withSkipTlsVerify(true).build();
        console = new TestConsole();
        publisher = new SkillPublisher(registry, console);
    }

    @Test
    void publishReturnsReportAndDescribesTheSkillInTheManifest() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");

        ArtifactPublishReport report = publisher.publish(skill, ref("single/pull-request", "1.2.0"), List.of(), Map.of("custom.team", "platform"), null);

        assertThat(report.artifacts()).singleElement().satisfies(entry -> {
            assertThat(entry.name()).isEqualTo("pull-request");
            assertThat(entry.ref()).isEqualTo("%s/single/pull-request:1.2.0".formatted(registryUrl));
            assertThat(entry.version()).isEqualTo("1.2.0");
            assertThat(entry.digest()).startsWith("sha256:");
            assertThat(entry.description()).isEqualTo("The pull-request skill.");
        });
        Manifest manifest = registry.getManifest(ref("single/pull-request", "1.2.0"));
        assertThat(manifest.getArtifactTypeAsString()).isEqualTo(SkillMediaTypes.SKILL_ARTIFACT_TYPE);
        assertThat(manifest.getLayers()).singleElement()
                .satisfies(layer -> assertThat(layer.getMediaType()).isEqualTo(SkillMediaTypes.SKILL_CONTENT_LAYER));
        assertThat(manifest.getAnnotations())
                .containsEntry(SkillAnnotations.SKILL_NAME, "pull-request")
                .containsEntry("org.opencontainers.image.version", "1.2.0")
                .containsEntry("org.opencontainers.image.licenses", "Apache-2.0")
                .containsEntry("custom.team", "platform");
    }

    @Test
    void publishedSkillCanBeInstalledWithoutFilesThatMustNotBeShared() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");
        Files.writeString(skill.resolve(".env"), "TOKEN=secret");
        Files.createDirectories(skill.resolve("scripts"));
        Files.writeString(skill.resolve("scripts").resolve("run.sh"), "echo run");
        publisher.publish(skill, ref("installable/pull-request", "1.0.0"), List.of(), Map.of(), null);
        Path project = Files.createDirectory(tempDir.resolve("project"));

        new SkillInstaller(registry, console).install(SkillsProject.load(project), SkillRef.parse("%s/installable/pull-request:1.0.0".formatted(registryUrl)), List.of());

        Path installed = project.resolve(".agents/skills/pull-request");
        assertThat(installed.resolve("SKILL.md")).exists();
        assertThat(installed.resolve("scripts/run.sh")).hasContent("echo run");
        assertThat(installed.resolve(".env")).doesNotExist();
    }

    @Test
    void skillRecordedInACollectionIsInstalledByItsDigestEvenIfTheTagMoved() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");
        Files.writeString(skill.resolve("content.md"), "first");
        ArtifactEntry recorded = publisher.publish(skill, ref("pinned/pull-request", "1.0.0"), List.of(), Map.of(), null).artifacts().getFirst();
        Files.writeString(skill.resolve("content.md"), "second");
        publisher.publish(skill, ref("pinned/pull-request", "1.0.0"), List.of(), Map.of(), null);
        Path project = Files.createDirectory(tempDir.resolve("project"));
        String installRef = new SkillCollection.Skill("pull-request", "1.0.0", null, recorded.ref(), recorded.digest()).installRef();

        new SkillInstaller(registry, console).install(SkillsProject.load(project), SkillRef.parse(installRef), List.of());

        assertThat(project.resolve(".agents/skills/pull-request/content.md")).hasContent("first");
        SkillsLockfile.Source source = SkillsLockfile.load(project).find("pull-request").source();
        assertThat(source.tag()).isEqualTo("1.0.0");
        assertThat(source.digest()).isEqualTo(recorded.digest());
        assertThat(SkillsManifest.load(project).find("pull-request").version()).isEqualTo("1.0.0");
    }

    @Test
    void publishAppliesAdditionalTagsToTheSameArtifact() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");

        ArtifactEntry entry = publisher.publish(skill, ref("tagged/pull-request", "1.0.0"), List.of("latest", "stable"), Map.of(), null)
                .artifacts().getFirst();

        assertThat(registry.getManifest(ref("tagged/pull-request", "latest")).getDigest()).isEqualTo(entry.digest());
        assertThat(registry.getManifest(ref("tagged/pull-request", "stable")).getDigest()).isEqualTo(entry.digest());
        assertThat(console.out()).contains("Tagged: %s/tagged/pull-request:latest".formatted(registryUrl));
    }

    @Test
    void publishWritesReportWhenAsked() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");
        Path reportFile = tempDir.resolve("report.json");

        ArtifactPublishReport report = publisher.publish(skill, ref("reported/pull-request", "1.0.0"), List.of(), Map.of(), reportFile);

        assertThat(ArtifactPublishReport.load(reportFile)).isEqualTo(report);
    }

    @Test
    void publishRejectsWhatIsNotAValidSkillBeforeContactingTheRegistry() throws IOException {
        Path skill = createSkill(tempDir, "pull-request", "pull-request");

        assertThatThrownBy(() -> publisher.publish(skill, ref("invalid/pull-request", "latest"), List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("is not a valid semver version");
        assertThatThrownBy(() -> publisher.publish(skill, ref("invalid/my-skill", "1.0.0"), List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must end with the skill name 'pull-request'");
        assertThatThrownBy(() -> publisher.publish(createSkill(tempDir, "renamed", "pull-request"), ref("invalid/pull-request", "1.0.0"), List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("does not match skill name 'pull-request'");
        assertThatThrownBy(() -> publisher.publish(Files.createDirectory(tempDir.resolve("empty")), ref("invalid/empty", "1.0.0"), List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("SKILL.md not found");
        assertThatThrownBy(() -> registry.getManifest(ref("invalid/pull-request", "1.0.0"))).isInstanceOf(OrasException.class);
    }

    @Test
    void publishAllPublishesEverySkillUnderTheBaseReference() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("skills"));
        createSkill(parent, "alpha", "alpha");
        createSkill(parent, "beta", "beta");
        Files.createDirectory(parent.resolve("not-a-skill"));
        Path reportFile = tempDir.resolve("report.json");

        ArtifactPublishReport report = publisher.publishAll(parent, "%s/all".formatted(registryUrl), "2.0.0", List.of("latest"), Map.of(), reportFile);

        assertThat(report.artifacts()).extracting(ArtifactEntry::ref).containsExactly(
                "%s/all/alpha:2.0.0".formatted(registryUrl), "%s/all/beta:2.0.0".formatted(registryUrl));
        assertThat(ArtifactPublishReport.load(reportFile).artifacts()).isEqualTo(report.artifacts());
        assertThat(registry.getManifest(ref("all/beta", "latest")).getDigest()).isEqualTo(report.artifacts().get(1).digest());
    }

    @Test
    void publishAllChecksEverySkillBeforePublishingAny() throws IOException {
        Path parent = Files.createDirectory(tempDir.resolve("skills"));
        createSkill(parent, "alpha", "alpha");
        createSkill(parent, "beta", "not-beta");

        assertThatThrownBy(() -> publisher.publishAll(parent, "%s/checked".formatted(registryUrl), "1.0.0", List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill directory name 'beta' does not match skill name 'not-beta'");
        assertThatThrownBy(() -> registry.getManifest(ref("checked/alpha", "1.0.0"))).isInstanceOf(OrasException.class);
    }

    @Test
    void publishAllFailsWhenThereIsNoSkill() {
        assertThatThrownBy(() -> publisher.publishAll(tempDir, "%s/none".formatted(registryUrl), "1.0.0", List.of(), Map.of(), null))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("No skill found");
    }

    private ContainerRef ref(String repository, String tag) {
        return ContainerRef.parse("%s/%s".formatted(registryUrl, repository)).withTag(tag);
    }

    private static Path createSkill(Path parent, String directoryName, String skillName) throws IOException {
        Path directory = Files.createDirectories(parent.resolve(directoryName));
        Files.writeString(directory.resolve("SKILL.md"), """
                ---
                name: %s
                description: The %s skill.
                license: Apache-2.0
                ---
                # %s
                """.formatted(skillName, skillName, skillName));
        return directory;
    }

}
