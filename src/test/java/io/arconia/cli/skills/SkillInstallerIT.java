package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.Annotations;
import land.oras.ArtifactType;
import land.oras.ContainerRef;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.artifact.ArtifactConfigParser;
import io.arconia.cli.artifact.ArtifactInfo;
import io.arconia.cli.artifact.ArtifactPublisher;
import io.arconia.cli.project.oci.ProjectConfig;
import io.arconia.cli.project.oci.ProjectMediaTypes;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link SkillInstaller}.
 */
class SkillInstallerIT extends OciIntegrationTests {

    @TempDir
    Path sourceDir;

    @TempDir
    Path projectRoot;

    private String registryUrl;
    private Registry registry;
    private SkillInstaller installer;

    @BeforeEach
    void setUp() {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder()
                .withRegistry(registryUrl)
                .withInsecure(true)
                .withSkipTlsVerify(true)
                .build();
        installer = new SkillInstaller(registry, new TestConsole());
    }

    @Test
    void installsSkillAndRecordsIt() throws IOException {
        String ref = publishSkill("install-basic", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "scripts/run.sh", "echo run"));

        SkillsLockfile.LockfileEntry result = installer.install(project(), SkillRef.parse(ref), List.of());

        Path installed = projectRoot.resolve(".agents/skills/pull-request");
        assertThat(result.name()).isEqualTo("pull-request");
        assertThat(result.path()).isEqualTo(".agents/skills/pull-request");
        assertThat(result.source().digest()).startsWith("sha256:");
        assertThat(installed.resolve("SKILL.md")).exists();
        assertThat(installed.resolve("scripts/run.sh")).hasContent("echo run");
        assertThat(SkillsLockfile.load(projectRoot).find("pull-request")).isNotNull();
        assertThat(SkillsManifest.load(projectRoot).find("pull-request")).isNotNull();
        assertThat(leftovers()).isEmpty();
    }

    @Test
    void whenNewVersionInstalledThenFilesOfPreviousVersionAreGone() throws IOException {
        String first = publishSkill("install-replace", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "old.md", "old"));
        String second = publishSkill("install-replace", "pull-request", "1.1.0", Map.of("SKILL.md", skillFile("pull-request"), "new.md", "new"));
        installer.install(project(), SkillRef.parse(first), List.of());

        installer.install(project(), SkillRef.parse(second), List.of());

        Path installed = projectRoot.resolve(".agents/skills/pull-request");
        assertThat(installed.resolve("new.md")).exists();
        assertThat(installed.resolve("old.md")).doesNotExist();
        assertThat(SkillsLockfile.load(projectRoot).find("pull-request").source().tag()).isEqualTo("1.1.0");
        assertThat(leftovers()).isEmpty();
    }

    @Test
    void whenOtherSkillsAreInstalledThenTheyAreLeftUntouched() throws IOException {
        Path other = Files.createDirectories(projectRoot.resolve(".agents/skills/code-review"));
        Files.writeString(other.resolve("SKILL.md"), "# mine");
        String ref = publishSkill("install-others", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));

        installer.install(project(), SkillRef.parse(ref), List.of());

        assertThat(other.resolve("SKILL.md")).hasContent("# mine");
        assertThat(projectRoot.resolve(".agents/skills")).isDirectoryContaining(path -> path.getFileName().toString().equals("pull-request"));
    }

    @Test
    void whenSkillNameDiffersFromReferenceThenNothingIsInstalled() throws IOException {
        // The skill 'pull-request' published under a repository named 'my-skill'
        Path skillDirectory = createSkillDirectory("pull-request", Map.of("SKILL.md", skillFile("pull-request")));
        String ref = "%s/install-mismatch/my-skill:1.0.0".formatted(registryUrl);
        // The CLI refuses to publish such a skill: publish it the way another tool could.
        new ArtifactPublisher(registry).publish(ArtifactInfo.builder()
                .config(ArtifactConfigParser.fromObject(Map.of("name", "pull-request"), SkillMediaTypes.SKILL_CONFIG))
                .annotations(Annotations.empty())
                .path(skillDirectory)
                .containerRef(ContainerRef.parse(ref))
                .artifactType(ArtifactType.from(SkillMediaTypes.SKILL_ARTIFACT_TYPE))
                .contentType(SkillMediaTypes.SKILL_CONTENT_LAYER)
                .build());

        assertThatThrownBy(() -> installer.install(project(), SkillRef.parse(ref), List.of()))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("contains the skill 'pull-request'")
                .hasMessageContaining("does not match the name 'my-skill'");

        assertNothingInstalled();
    }

    @Test
    void whenArtifactIsNotASkillThenNothingIsInstalled() throws IOException {
        Files.writeString(sourceDir.resolve("README.md"), "# Not a skill");
        String ref = "%s/install-not-a-skill/template:1.0.0".formatted(registryUrl);
        new ArtifactPublisher(registry).publish(ArtifactInfo.builder()
                .config(ProjectConfig.builder().name("template").description("A project template").build().toConfig())
                .annotations(Annotations.empty())
                .path(sourceDir)
                .containerRef(ContainerRef.parse(ref))
                .artifactType(ArtifactType.from(ProjectMediaTypes.PROJECT_ARTIFACT_TYPE))
                .contentType(ProjectMediaTypes.PROJECT_ARTIFACT_CONTENT_LAYER)
                .build());

        assertThatThrownBy(() -> installer.install(project(), SkillRef.parse(ref), List.of()))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("is not an agent skill");

        assertNothingInstalled();
    }

    @Test
    void whenVendorDirectoryHoldsUserContentThenNothingIsInstalled() throws IOException {
        Path userContent = Files.createDirectories(projectRoot.resolve(".claude/skills/pull-request"));
        Files.writeString(userContent.resolve("notes.md"), "my own notes");
        String ref = publishSkill("install-vendor-conflict", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));

        assertThatThrownBy(() -> installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills")))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("was not created by the Arconia CLI");

        assertThat(userContent.resolve("notes.md")).hasContent("my own notes");
        assertNothingInstalled();
    }

    @Test
    void whenInstalledAgainThenVendorSymlinkIsReplaced() throws IOException {
        String ref = publishSkill("install-vendor-link", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));
        installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills"));

        installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills"));

        Path link = projectRoot.resolve(".claude/skills/pull-request");
        assertThat(Files.isSymbolicLink(link)).isTrue();
        assertThat(link.resolve("SKILL.md")).exists();
    }

    @Test
    void whenInstallPathIsNotASkillDirectoryThenItIsKept() throws IOException {
        Path existing = Files.createDirectories(projectRoot.resolve(".agents/skills/pull-request"));
        Files.writeString(existing.resolve("notes.md"), "not a skill");
        String ref = publishSkill("install-existing", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));

        assertThatThrownBy(() -> installer.install(project(), SkillRef.parse(ref), List.of()))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("is not a skill directory");

        assertThat(existing.resolve("notes.md")).hasContent("not a skill");
        assertThat(leftovers()).isEmpty();
    }

    private String publishSkill(String namespace, String name, String tag, Map<String, String> files) throws IOException {
        Path skillDirectory = createSkillDirectory(name, files);
        String ref = "%s/%s/%s:%s".formatted(registryUrl, namespace, name, tag);
        new SkillPublisher(registry, new TestConsole()).publish(skillDirectory, ContainerRef.parse(ref), List.of(), Map.of(), null);
        return ref;
    }

    private Path createSkillDirectory(String name, Map<String, String> files) throws IOException {
        Path skillDirectory = Files.createTempDirectory(sourceDir, "skill").resolve(name);
        for (var file : files.entrySet()) {
            Path path = skillDirectory.resolve(file.getKey());
            Files.createDirectories(path.getParent());
            Files.writeString(path, file.getValue());
        }
        return skillDirectory;
    }

    private static String skillFile(String name) {
        return """
                ---
                name: %s
                description: A test skill.
                license: Apache-2.0
                ---
                # Test skill
                """.formatted(name);
    }

    private void assertNothingInstalled() throws IOException {
        assertThat(projectRoot.resolve(".agents")).doesNotExist();
        assertThat(projectRoot.resolve("skills.json")).doesNotExist();
        assertThat(projectRoot.resolve("skills.lock.json")).doesNotExist();
        assertThat(leftovers()).isEmpty();
    }

    /**
     * Temporary directories left behind in the project by the installer.
     */
    private List<Path> leftovers() throws IOException {
        try (var entries = Files.list(projectRoot)) {
            return entries
                    .filter(path -> path.getFileName().toString().startsWith(".arconia-tmp"))
                    .filter(path -> Files.exists(path, LinkOption.NOFOLLOW_LINKS))
                    .toList();
        }
    }

    @Test
    void whenInstalledFromManifestThenManifestIsNotRewritten() throws IOException {
        String ref = publishSkill("declared-untouched", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));
        String handWritten = """
                {"skills":[
                    {"name":"pull-request", "source":"%s", "version":"1.0.0"}
                ]}
                """.formatted(ref.substring(0, ref.lastIndexOf(':')));
        Files.writeString(projectRoot.resolve("skills.json"), handWritten);
        SkillsManifest.SkillEntry entry = SkillsManifest.load(projectRoot).find("pull-request");

        installer.installDeclared(project(), entry);
        installer.installDeclared(project(), entry);

        assertThat(projectRoot.resolve("skills.json")).hasContent(handWritten);
        assertThat(projectRoot.resolve(".agents/skills/pull-request/SKILL.md")).exists();
        assertThat(SkillsLockfile.load(projectRoot).find("pull-request").source().tag()).isEqualTo("1.0.0");
    }

    @Test
    void whenLockedThenInstallFromManifestRestoresTheLockedContent() throws IOException {
        String ref = publishSkill("declared-locked", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "original"));
        installer.install(project(), SkillRef.parse(ref), List.of());
        SkillsManifest.SkillEntry entry = SkillsManifest.load(projectRoot).find("pull-request");
        String lockedDigest = SkillsLockfile.load(projectRoot).find("pull-request").source().digest();

        // The same version is published again with different content, and the skill directory is lost
        publishSkill("declared-locked", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "changed"));
        org.springframework.util.FileSystemUtils.deleteRecursively(projectRoot.resolve(".agents"));

        installer.installDeclared(project(), entry);

        assertThat(projectRoot.resolve(".agents/skills/pull-request/content.md")).hasContent("original");
        assertThat(SkillsLockfile.load(projectRoot).find("pull-request").source().digest()).isEqualTo(lockedDigest);
    }

    @Test
    void whenDeclaredVersionDiffersFromLockThenItIsResolvedAndLocked() throws IOException {
        String first = publishSkill("declared-changed", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "one"));
        publishSkill("declared-changed", "pull-request", "1.1.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "two"));
        installer.install(project(), SkillRef.parse(first), List.of());
        SkillsManifest.SkillEntry declared = new SkillsManifest.SkillEntry("pull-request", SkillsManifest.load(projectRoot).find("pull-request").source(), "1.1.0", null);

        installer.installDeclared(project(), declared);

        assertThat(projectRoot.resolve(".agents/skills/pull-request/content.md")).hasContent("two");
        assertThat(SkillsLockfile.load(projectRoot).find("pull-request").source().tag()).isEqualTo("1.1.0");
    }

    @Test
    void whenAddedAgainUnchangedThenManifestIsNotRewritten() throws IOException {
        String ref = publishSkill("add-unchanged", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));
        installer.install(project(), SkillRef.parse(ref), List.of());
        Path manifest = projectRoot.resolve("skills.json");
        String reformatted = Files.readString(manifest).replace("  ", "\t");
        Files.writeString(manifest, reformatted);

        installer.install(project(), SkillRef.parse(ref), List.of());

        assertThat(manifest).hasContent(reformatted);
    }

    @Test
    void whenInstalledAgainUnchangedThenLockfileIsNotRewritten() throws IOException {
        String ref = publishSkill("lock-unchanged", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));
        installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills"));
        String lockfile = Files.readString(projectRoot.resolve("skills.lock.json"));

        installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills"));
        installer.installDeclared(project(), SkillsManifest.load(projectRoot).find("pull-request"));

        assertThat(projectRoot.resolve("skills.lock.json")).hasContent(lockfile);
        assertThat(lockfile).contains("\".claude/skills/pull-request\"").doesNotContain("null");
        assertThat(Files.readString(projectRoot.resolve("skills.json"))).doesNotContain("null");
    }

    @Test
    void whenSkillOfThatNameIsInstalledFromAnotherSourceThenItIsRefused() throws IOException {
        String first = publishSkill("source-one", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "one"));
        String second = publishSkill("source-two", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request"), "content.md", "two"));
        installer.install(project(), SkillRef.parse(first), List.of());

        assertThatThrownBy(() -> installer.install(project(), SkillRef.parse(second), List.of()))
                .isInstanceOf(io.arconia.cli.core.CliException.class)
                .hasMessageContaining("A skill named 'pull-request' is already installed from")
                .hasMessageContaining("source-one/pull-request");

        assertThat(projectRoot.resolve(".agents/skills/pull-request/content.md")).hasContent("one");
    }

    @Test
    void uninstallDeletesFilesAndRecords() throws IOException {
        String ref = publishSkill("uninstall", "pull-request", "1.0.0", Map.of("SKILL.md", skillFile("pull-request")));
        SkillsLockfile.LockfileEntry installed = installer.install(project(), SkillRef.parse(ref), List.of(".claude/skills"));

        List<String> leftInPlace = SkillInstaller.uninstall(project(), installed, new TestConsole());

        assertThat(leftInPlace).isEmpty();
        assertThat(projectRoot.resolve(".agents/skills/pull-request")).doesNotExist();
        assertThat(projectRoot.resolve(".claude/skills/pull-request")).doesNotExist();
        assertThat(SkillsLockfile.load(projectRoot).skills()).isEmpty();
        assertThat(SkillsManifest.load(projectRoot).skills()).isEmpty();
    }

    private SkillsProject project() throws IOException {
        return SkillsProject.load(projectRoot);
    }

}
