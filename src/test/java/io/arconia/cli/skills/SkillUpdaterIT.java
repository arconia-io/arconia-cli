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
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.skills.SkillUpdater.UpdateCheckResult;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link SkillUpdater}.
 */
class SkillUpdaterIT extends OciIntegrationTests {

    @TempDir
    Path sourceDir;

    @TempDir
    Path projectRoot;

    private String registryUrl;
    private SkillPublisher publisher;
    private SkillInstaller installer;
    private SkillUpdater updater;

    @BeforeEach
    void setUp() {
        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        Registry registry = Registry.builder()
                .withRegistry(registryUrl)
                .withInsecure(true)
                .withSkipTlsVerify(true)
                .build();
        publisher = new SkillPublisher(registry, new TestConsole());
        installer = new SkillInstaller(registry, new TestConsole());
        updater = new SkillUpdater(registry);
    }

    @Test
    void whenNewerVersionExistsThenUpdateMovesToIt() throws IOException {
        publish("update-newer", "1.0.0", "one");
        publish("update-newer", "1.1.0", "two");
        publish("update-newer", "1.2.0-rc.1", "pre-release");
        SkillsLockfile.LockfileEntry installed = install("update-newer", "1.0.0");

        UpdateCheckResult result = updater.checkForUpdate(installed);

        assertThat(result).isInstanceOfSatisfying(UpdateCheckResult.UpdateAvailable.class, update -> {
            assertThat(update.currentTag()).isEqualTo("1.0.0");
            assertThat(update.newestTag()).isEqualTo("1.1.0");
        });
    }

    @Test
    void whenLatestTagPointsToOlderVersionThenSkillIsNotDowngraded() throws IOException {
        publish("update-no-downgrade", "1.0.0", "one", "latest");
        publish("update-no-downgrade", "1.1.0", "two");
        SkillsLockfile.LockfileEntry installed = install("update-no-downgrade", "1.1.0");

        UpdateCheckResult result = updater.checkForUpdate(installed);

        assertThat(result).isInstanceOfSatisfying(UpdateCheckResult.UpToDate.class,
                upToDate -> assertThat(upToDate.tag()).isEqualTo("1.1.0"));
    }

    @Test
    void whenInstalledFromMovingTagThenUpdateFollowsThatTag() throws IOException {
        publish("update-moving", "1.0.0", "one", "latest");
        SkillsLockfile.LockfileEntry installed = install("update-moving", "latest");

        assertThat(updater.checkForUpdate(installed)).isInstanceOf(UpdateCheckResult.UpToDate.class);

        publish("update-moving", "2.0.0", "two", "latest");

        assertThat(updater.checkForUpdate(installed)).isInstanceOfSatisfying(UpdateCheckResult.UpdateAvailable.class, update -> {
            assertThat(update.currentTag()).isEqualTo("latest");
            assertThat(update.newestTag()).isEqualTo("latest");
        });
    }

    @Test
    void whenSameVersionIsPublishedAgainThenContentIsRefreshed() throws IOException {
        publish("update-republished", "1.0.0", "one");
        SkillsLockfile.LockfileEntry installed = install("update-republished", "1.0.0");
        publish("update-republished", "1.0.0", "changed");

        UpdateCheckResult result = updater.checkForUpdate(installed);

        assertThat(result).isInstanceOfSatisfying(UpdateCheckResult.UpdateAvailable.class,
                update -> assertThat(update.newestTag()).isEqualTo("1.0.0"));
    }

    private void publish(String namespace, String tag, String content, String... additionalTags) throws IOException {
        Path skillDirectory = Files.createTempDirectory(sourceDir, "skill").resolve("pull-request");
        Files.createDirectories(skillDirectory);
        Files.writeString(skillDirectory.resolve("SKILL.md"), """
                ---
                name: pull-request
                description: A test skill.
                license: Apache-2.0
                ---
                # Test skill
                """);
        Files.writeString(skillDirectory.resolve("content.md"), content);
        publisher.publish(skillDirectory, ContainerRef.parse(ref(namespace, tag)), List.of(additionalTags), Map.of(), null);
    }

    private SkillsLockfile.LockfileEntry install(String namespace, String tag) throws IOException {
        installer.install(SkillsProject.load(projectRoot), SkillRef.parse(ref(namespace, tag)), List.of());
        return SkillsLockfile.load(projectRoot).find("pull-request");
    }

    private String ref(String namespace, String tag) {
        return "%s/%s/pull-request:%s".formatted(registryUrl, namespace, tag);
    }

}
