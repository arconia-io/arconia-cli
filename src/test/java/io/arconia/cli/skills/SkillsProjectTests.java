package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.skills.SkillsLockfile.LockfileEntry;
import io.arconia.cli.skills.SkillsLockfile.Source;
import io.arconia.cli.skills.SkillsManifest.SkillEntry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SkillsProject}.
 */
class SkillsProjectTests {

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    private static final SkillEntry DECLARED = new SkillEntry("pull-request", "ghcr.io/org/skills/pull-request", "1.2.0", null);

    private static final LockfileEntry INSTALLED = new LockfileEntry("pull-request", ".agents/skills/pull-request", null,
            new Source("ghcr.io", "org/skills/pull-request", "1.2.0", DIGEST, "ghcr.io/org/skills/pull-request:1.2.0@" + DIGEST),
            "2026-01-01T10:00:00Z");

    @TempDir
    Path projectRoot;

    @Test
    void saveWritesNothingWhenNothingChanged() throws IOException {
        SkillsProject project = SkillsProject.load(projectRoot);

        project.remove("unknown");
        project.save();

        assertThat(projectRoot).isEmptyDirectory();
    }

    @Test
    void saveWritesOnlyTheFileThatChanged() throws IOException {
        SkillsProject project = SkillsProject.load(projectRoot);

        project.lock(INSTALLED);
        project.save();

        assertThat(projectRoot.resolve("skills.lock.json")).exists();
        assertThat(projectRoot.resolve("skills.json")).doesNotExist();
    }

    @Test
    void declaringASkillAsItAlreadyIsDoesNotRewriteTheManifest() throws IOException {
        String handWritten = "{\"skills\":[{\"name\":\"pull-request\",\"source\":\"ghcr.io/org/skills/pull-request\",\"version\":\"1.2.0\"}]}";
        Files.writeString(projectRoot.resolve("skills.json"), handWritten);
        SkillsProject project = SkillsProject.load(projectRoot);

        project.declare(DECLARED);
        project.save();

        assertThat(projectRoot.resolve("skills.json")).hasContent(handWritten);
    }

    @Test
    void changesAreKeptInMemoryUntilSaved() throws IOException {
        SkillsProject project = SkillsProject.load(projectRoot);

        project.declare(DECLARED);
        project.lock(INSTALLED);

        assertThat(project.manifest().find("pull-request")).isEqualTo(DECLARED);
        assertThat(project.lockfile().find("pull-request")).isEqualTo(INSTALLED);
        assertThat(projectRoot).isEmptyDirectory();

        project.save();
        project.remove("pull-request");
        project.save();

        SkillsProject reloaded = SkillsProject.load(projectRoot);
        assertThat(reloaded.manifest().skills()).isEmpty();
        assertThat(reloaded.lockfile().skills()).isEmpty();
    }

}
