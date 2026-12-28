package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillsLockfile.LockfileEntry;
import io.arconia.cli.skills.SkillsLockfile.Source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillsLockfile}.
 */
class SkillsLockfileTests {

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    @TempDir
    Path projectRoot;

    private static final LockfileEntry PULL_REQUEST = entry("pull-request", "1.2.0", null);
    private static final LockfileEntry REVIEW = entry("review", "2.0.0", List.of(".claude/skills/review"));

    @Test
    void loadReturnsEmptyLockfileWhenTheProjectHasNone() throws IOException {
        SkillsLockfile lockfile = SkillsLockfile.load(projectRoot);

        assertThat(lockfile.skills()).isEmpty();
        assertThat(lockfile.lockfileVersion()).isEqualTo(SkillsLockfile.CURRENT_VERSION);
        assertThat(projectRoot.resolve("skills.lock.json")).doesNotExist();
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        SkillsLockfile lockfile = SkillsLockfile.empty().with(PULL_REQUEST).with(REVIEW);

        lockfile.save(projectRoot);

        assertThat(SkillsLockfile.load(projectRoot)).isEqualTo(lockfile);
        assertThat(Files.readString(projectRoot.resolve("skills.lock.json")))
                .doesNotContain("null", "allPaths", "repositoryRef")
                .endsWith("\n");
    }

    @Test
    void loadRefusesALockfileOfANewerFormat() throws IOException {
        Files.writeString(projectRoot.resolve("skills.lock.json"), """
                { "lockfileVersion": 2, "generatedAt": "2026-01-01T00:00:00Z", "skills": [] }
                """);

        assertThatThrownBy(() -> SkillsLockfile.load(projectRoot))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("has format version 2")
                .hasMessageContaining("Update the Arconia CLI");
    }

    @Test
    void loadFailsClearlyWhenTheFileIsNotValid() throws IOException {
        Files.writeString(projectRoot.resolve("skills.lock.json"), "{ not json");

        assertThatThrownBy(() -> SkillsLockfile.load(projectRoot))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("skills.lock.json");
    }

    @Test
    void findReturnsTheSkillWithThatName() {
        SkillsLockfile lockfile = SkillsLockfile.empty().with(PULL_REQUEST).with(REVIEW);

        assertThat(lockfile.find("review")).isEqualTo(REVIEW);
        assertThat(lockfile.find("other")).isNull();
    }

    @Test
    void withAddsANewSkillAtTheEndAndReplacesAnExistingOneInPlace() {
        SkillsLockfile lockfile = SkillsLockfile.empty().with(PULL_REQUEST).with(REVIEW);
        LockfileEntry newer = entry("pull-request", "1.3.0", null);

        assertThat(lockfile.with(newer).skills()).containsExactly(newer, REVIEW);
        assertThat(lockfile.skills()).containsExactly(PULL_REQUEST, REVIEW);
    }

    @Test
    void withoutRemovesTheSkillWithThatName() {
        SkillsLockfile lockfile = SkillsLockfile.empty().with(PULL_REQUEST).with(REVIEW);

        assertThat(lockfile.without("pull-request").skills()).containsExactly(REVIEW);
    }

    @Test
    void allPathsListsTheDirectoryThenTheLinks() {
        assertThat(PULL_REQUEST.allPaths()).containsExactly(".agents/skills/pull-request");
        assertThat(REVIEW.allPaths()).containsExactly(".agents/skills/review", ".claude/skills/review");
        assertThat(entry("empty", "1.0.0", List.of()).additionalPaths()).isNull();
    }

    @Test
    void sourceOfAResolvedReference() {
        Source source = Source.of(new SkillRef("ghcr.io", "org/skills/pull-request", null, DIGEST));

        assertThat(source).isEqualTo(new Source("ghcr.io", "org/skills/pull-request", "latest", DIGEST, "ghcr.io/org/skills/pull-request@" + DIGEST));
        assertThat(source.repositoryRef()).isEqualTo("ghcr.io/org/skills/pull-request");
    }

    @Test
    void sourceRequiresAValidDigest() {
        assertThatThrownBy(() -> new Source("ghcr.io", "org/skill", "1.0.0", "abc", "ref"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid digest format");
        assertThatThrownBy(() -> new Source("ghcr.io", "org/skill", "", DIGEST, "ref")).hasMessageContaining("tag cannot be null or empty");
    }

    @Test
    void entryRequiresNamePathSourceAndTime() {
        Source source = PULL_REQUEST.source();
        assertThatThrownBy(() -> new LockfileEntry("", "path", null, source, "now")).hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new LockfileEntry("name", " ", null, source, "now")).hasMessageContaining("path cannot be null or empty");
        assertThatThrownBy(() -> new LockfileEntry("name", "path", null, null, "now")).hasMessageContaining("source cannot be null");
        assertThatThrownBy(() -> new LockfileEntry("name", "path", null, source, null)).hasMessageContaining("installedAt cannot be null or empty");
    }

    private static LockfileEntry entry(String name, String tag, List<String> additionalPaths) {
        return new LockfileEntry(name, ".agents/skills/" + name, additionalPaths,
                new Source("ghcr.io", "org/skills/" + name, tag, DIGEST, "ghcr.io/org/skills/%s:%s@%s".formatted(name, tag, DIGEST)),
                "2026-01-01T10:00:00Z");
    }

}
