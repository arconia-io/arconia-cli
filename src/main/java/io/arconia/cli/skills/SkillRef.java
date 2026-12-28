package io.arconia.cli.skills;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;

import io.arconia.cli.utils.OciUtils;

/**
 * The OCI reference of an agent skill: where it is published and which version of it is meant.
 *
 * @param registry the registry host (e.g. {@code ghcr.io})
 * @param repository the repository in the registry (e.g. {@code org/skills/pull-request})
 * @param tag the version tag, if any
 * @param digest the digest of the artifact, if known
 */
public record SkillRef(
        String registry,
        String repository,
        @Nullable String tag,
        @Nullable String digest
) {

    public SkillRef {
        Assert.hasText(registry, "registry cannot be null or empty");
        Assert.hasText(repository, "repository cannot be null or empty");
        if (!StringUtils.hasText(tag) && !StringUtils.hasText(digest)) {
            throw new IllegalArgumentException("At least one of tag or digest must be specified");
        }
    }

    /**
     * Parses a reference such as {@code ghcr.io/org/skills/pull-request:1.2.0}.
     * Without a tag or a digest, the tag is {@code latest}.
     *
     * @throws IllegalArgumentException if the reference is not valid, or does not end with a valid skill name
     */
    public static SkillRef parse(String reference) {
        Assert.hasText(reference, "reference cannot be null or empty");
        ContainerRef containerRef = ContainerRef.parse(reference);
        SkillRef skillRef = new SkillRef(containerRef.getRegistry(), containerRef.getFullRepository(), containerRef.getTag(), containerRef.getDigest());
        // The last segment is the skill name, which becomes a directory name.
        SkillConfig.validateName(skillRef.skillName());
        return skillRef;
    }

    public SkillRef withTag(String newTag) {
        return new SkillRef(registry, repository, newTag, digest);
    }

    public SkillRef withDigest(String newDigest) {
        return new SkillRef(registry, repository, tag, newDigest);
    }

    /**
     * Returns the name of the skill: the last segment of the repository.
     */
    public String skillName() {
        return repository.substring(repository.lastIndexOf('/') + 1);
    }

    /**
     * Returns the registry and repository, without tag or digest.
     */
    public String source() {
        return "%s/%s".formatted(registry, repository);
    }

    public String effectiveTag() {
        return StringUtils.hasText(tag) ? tag : OciUtils.DEFAULT_TAG;
    }

    public String fullTagReference() {
        return "%s:%s".formatted(source(), effectiveTag());
    }

    /**
     * Returns the reference with everything that is known: the tag, the digest or both.
     */
    public String fullReference() {
        if (!StringUtils.hasText(digest)) {
            return fullTagReference();
        }
        return StringUtils.hasText(tag) ? "%s:%s@%s".formatted(source(), tag, digest) : "%s@%s".formatted(source(), digest);
    }

    public ContainerRef toContainerRef() {
        return ContainerRef.parse(fullReference());
    }

}
