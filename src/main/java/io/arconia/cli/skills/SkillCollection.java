package io.arconia.cli.skills;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.Index;
import land.oras.ManifestDescriptor;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.utils.OciUtils;

/**
 * A collection of agent skills: what an OCI index published as a collection lists,
 * and what the CLI keeps as the local copy of a registered collection.
 *
 * @param collectionName the name of the collection
 * @param collectionVersion the version of the collection
 * @param description what the collection is for
 * @param skills the skills of the collection
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SkillCollection(
        String collectionName,
        @Nullable String collectionVersion,
        @Nullable String description,
        List<Skill> skills
) {

    public SkillCollection {
        Assert.hasText(collectionName, "collectionName cannot be null or empty");
        skills = skills != null ? List.copyOf(skills) : List.of();
    }

    /**
     * A skill listed in a collection.
     *
     * @param name the name of the skill
     * @param version the version of the skill
     * @param description what the skill is for
     * @param ref the OCI reference of the skill
     * @param digest the digest of the skill artifact
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Skill(
            String name,
            @Nullable String version,
            @Nullable String description,
            @Nullable String ref,
            @Nullable String digest
    ) {

        public Skill {
            Assert.hasText(name, "name cannot be null or empty");
        }

        /**
         * Returns the reference to install the skill from: its reference with the digest the collection
         * recorded, as the tag may have been published again since. It is {@code null} if the collection
         * has no reference for the skill.
         */
        @JsonIgnore
        @Nullable
        public String installRef() {
            if (!StringUtils.hasText(ref)) {
                return null;
            }
            if (!StringUtils.hasText(digest) || ref.contains("@")) {
                return ref;
            }
            String tag = OciUtils.extractTag(ref);
            return "%s:%s@%s".formatted(OciUtils.extractRepoBase(ref), tag != null ? tag : OciUtils.DEFAULT_TAG, digest);
        }

    }

    /**
     * Reads a collection from its OCI index. Entries without a skill name are left out.
     *
     * @param fallbackName the name to use if the index does not have one
     */
    public static SkillCollection fromIndex(Index index, String fallbackName) {
        Assert.notNull(index, "index cannot be null");
        Map<String, String> annotations = index.getAnnotations() != null ? index.getAnnotations() : Map.of();
        String name = annotations.get(SkillAnnotations.COLLECTION_NAME);
        List<ManifestDescriptor> manifests = index.getManifests() != null ? index.getManifests() : List.of();
        return new SkillCollection(
                StringUtils.hasText(name) ? name : fallbackName,
                annotations.get(ArtifactAnnotations.OCI_VERSION),
                annotations.get(ArtifactAnnotations.OCI_DESCRIPTION),
                manifests.stream().map(SkillCollection::toSkill).filter(Objects::nonNull).toList());
    }

    @Nullable
    public Skill find(String skillName) {
        Assert.hasText(skillName, "skillName cannot be null or empty");
        return skills.stream().filter(skill -> skill.name().equals(skillName)).findFirst().orElse(null);
    }

    @Nullable
    private static Skill toSkill(ManifestDescriptor descriptor) {
        Map<String, String> annotations = descriptor.getAnnotations() != null ? descriptor.getAnnotations() : Map.of();
        String name = annotations.getOrDefault(SkillAnnotations.SKILL_NAME, annotations.get(ArtifactAnnotations.OCI_TITLE));
        if (!StringUtils.hasText(name)) {
            return null;
        }
        return new Skill(name,
                annotations.get(ArtifactAnnotations.OCI_VERSION),
                annotations.get(ArtifactAnnotations.OCI_DESCRIPTION),
                annotations.get(SkillAnnotations.SKILL_REF),
                descriptor.getDigest());
    }

}
