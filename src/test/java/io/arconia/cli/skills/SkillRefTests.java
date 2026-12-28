package io.arconia.cli.skills;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SkillRef}.
 */
class SkillRefTests {

    private static final String DIGEST = "sha256:" + "a".repeat(64);

    @Test
    void parseFullReference() {
        SkillRef ref = SkillRef.parse("ghcr.io/org/skills/pull-request:1.2.0");

        assertThat(ref).isEqualTo(new SkillRef("ghcr.io", "org/skills/pull-request", "1.2.0", null));
        assertThat(ref.skillName()).isEqualTo("pull-request");
        assertThat(ref.source()).isEqualTo("ghcr.io/org/skills/pull-request");
    }

    @Test
    void parseReferenceWithoutTagUsesLatest() {
        SkillRef ref = SkillRef.parse("ghcr.io/org/skills/pull-request");

        assertThat(ref.effectiveTag()).isEqualTo("latest");
        assertThat(ref.fullTagReference()).isEqualTo("ghcr.io/org/skills/pull-request:latest");
    }

    @Test
    void parseReferenceWithTagAndDigest() {
        SkillRef ref = SkillRef.parse("localhost:5000/skills/pull-request:1.2.0@" + DIGEST);

        assertThat(ref).isEqualTo(new SkillRef("localhost:5000", "skills/pull-request", "1.2.0", DIGEST));
        assertThat(ref.fullReference()).isEqualTo("localhost:5000/skills/pull-request:1.2.0@" + DIGEST);
        assertThat(ref.fullTagReference()).isEqualTo("localhost:5000/skills/pull-request:1.2.0");
    }

    @Test
    void parseRejectsEmptyReference() {
        assertThatThrownBy(() -> SkillRef.parse("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SkillRef.parse(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void skillNameIsTheLastSegmentOfTheRepository() {
        assertThat(new SkillRef("ghcr.io", "my-skill", "1.0.0", null).skillName()).isEqualTo("my-skill");
        assertThat(new SkillRef("ghcr.io", "a/b/c/my-skill", "1.0.0", null).skillName()).isEqualTo("my-skill");
    }

    @Test
    void fullReferenceUsesWhatIsKnown() {
        assertThat(new SkillRef("ghcr.io", "org/skill", "1.0.0", null).fullReference()).isEqualTo("ghcr.io/org/skill:1.0.0");
        assertThat(new SkillRef("ghcr.io", "org/skill", null, DIGEST).fullReference()).isEqualTo("ghcr.io/org/skill@" + DIGEST);
        assertThat(new SkillRef("ghcr.io", "org/skill", "1.0.0", DIGEST).fullReference()).isEqualTo("ghcr.io/org/skill:1.0.0@" + DIGEST);
        assertThat(new SkillRef("ghcr.io", "org/skill", null, DIGEST).effectiveTag()).isEqualTo("latest");
    }

    @Test
    void withTagAndWithDigestKeepTheRest() {
        SkillRef ref = new SkillRef("ghcr.io", "org/skill", "1.0.0", null);

        assertThat(ref.withTag("2.0.0")).isEqualTo(new SkillRef("ghcr.io", "org/skill", "2.0.0", null));
        assertThat(ref.withDigest(DIGEST)).isEqualTo(new SkillRef("ghcr.io", "org/skill", "1.0.0", DIGEST));
    }

    @Test
    void toContainerRefRoundTrips() {
        SkillRef ref = new SkillRef("ghcr.io", "org/skill", "1.0.0", DIGEST);

        assertThat(SkillRef.parse(ref.toContainerRef().toString()).source()).isEqualTo(ref.source());
        assertThat(ref.toContainerRef().getDigest()).isEqualTo(DIGEST);
    }

    @Test
    void registryRepositoryAndTagOrDigestAreRequired() {
        assertThatThrownBy(() -> new SkillRef("", "org/skill", "1.0.0", null)).hasMessageContaining("registry cannot be null or empty");
        assertThatThrownBy(() -> new SkillRef("ghcr.io", " ", "1.0.0", null)).hasMessageContaining("repository cannot be null or empty");
        assertThatThrownBy(() -> new SkillRef("ghcr.io", "org/skill", null, null)).hasMessageContaining("At least one of tag or digest");
    }

}
