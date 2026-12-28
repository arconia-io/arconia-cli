package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillsManifest.SkillEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillsManifest}.
 */
class SkillsManifestTests {

    @TempDir
    Path projectRoot;

    private static final SkillEntry PULL_REQUEST = new SkillEntry("pull-request", "ghcr.io/org/skills/pull-request", "1.2.0", null);
    private static final SkillEntry REVIEW = new SkillEntry("review", "ghcr.io/org/skills/review", "2.0.0", List.of(".claude/skills"));

    @Test
    void loadReturnsEmptyManifestWhenTheProjectHasNone() throws IOException {
        assertThat(SkillsManifest.load(projectRoot).skills()).isEmpty();
        assertThat(projectRoot.resolve("skills.json")).doesNotExist();
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        var manifest = new SkillsManifest(List.of(PULL_REQUEST, REVIEW));

        manifest.save(projectRoot);

        assertThat(SkillsManifest.load(projectRoot)).isEqualTo(manifest);
    }

    @Test
    void savedManifestLeavesOutWhatIsNotSet() throws IOException {
        new SkillsManifest(List.of(PULL_REQUEST, new SkillEntry("plain", "ghcr.io/org/skills/plain", null, List.of()))).save(projectRoot);

        assertThat(Files.readString(projectRoot.resolve("skills.json")))
                .doesNotContain("null", "additionalBasePaths")
                .endsWith("\n");
    }

    @Test
    void loadReadsAHandWrittenManifest() throws IOException {
        Files.writeString(projectRoot.resolve("skills.json"), """
                { "skills": [
                    { "name": "pull-request", "source": "ghcr.io/org/skills/pull-request", "version": "1.2.0", "additionalBasePaths": null, "note": "x" },
                    { "name": "plain", "source": "ghcr.io/org/skills/plain" }
                ], "somethingNew": true }
                """);

        assertThat(SkillsManifest.load(projectRoot).skills())
                .containsExactly(PULL_REQUEST, new SkillEntry("plain", "ghcr.io/org/skills/plain", null, null));
    }

    @Test
    void loadFailsClearlyWhenTheFileIsNotValid() throws IOException {
        Files.writeString(projectRoot.resolve("skills.json"), "{ not json");

        assertThatThrownBy(() -> SkillsManifest.load(projectRoot))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("skills.json");
    }

    @Test
    void findReturnsTheSkillWithThatName() {
        var manifest = new SkillsManifest(List.of(PULL_REQUEST, REVIEW));

        assertThat(manifest.find("review")).isEqualTo(REVIEW);
        assertThat(manifest.find("other")).isNull();
    }

    @Test
    void withAddsANewSkillAtTheEndAndReplacesAnExistingOneInPlace() {
        var manifest = new SkillsManifest(List.of(PULL_REQUEST, REVIEW));
        var newer = new SkillEntry("pull-request", "ghcr.io/org/skills/pull-request", "1.3.0", null);
        var other = new SkillEntry("other", "ghcr.io/org/skills/other", "1.0.0", null);

        assertThat(manifest.with(newer).skills()).containsExactly(newer, REVIEW);
        assertThat(manifest.with(other).skills()).containsExactly(PULL_REQUEST, REVIEW, other);
        assertThat(manifest.skills()).containsExactly(PULL_REQUEST, REVIEW);
    }

    @Test
    void withoutRemovesTheSkillWithThatName() {
        var manifest = new SkillsManifest(List.of(PULL_REQUEST, REVIEW));

        assertThat(manifest.without("pull-request").skills()).containsExactly(REVIEW);
        assertThat(manifest.without("other")).isEqualTo(manifest);
    }

    @Test
    void entryGivesItsReference() {
        assertThat(PULL_REQUEST.toRef()).isEqualTo(new SkillRef("ghcr.io", "org/skills/pull-request", "1.2.0", null));
        assertThat(new SkillEntry("plain", "ghcr.io/org/skills/plain", null, null).toRef().effectiveTag()).isEqualTo("latest");
    }

    @Test
    void entryRequiresNameAndSource() {
        assertThatThrownBy(() -> new SkillEntry("", "source", null, null)).hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new SkillEntry("name", " ", null, null)).hasMessageContaining("source cannot be null or empty");
    }

}
