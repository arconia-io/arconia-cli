package io.arconia.cli.skills;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import land.oras.ContainerRef;

/**
 * What a skills collection is published with.
 *
 * @param ref the reference to publish the collection to, including the semantic version tag
 * @param name the name of the collection
 * @param description the description of the collection, if any
 * @param additionalTags further tags for the same collection (e.g. {@code latest})
 * @param annotations additional annotations for the collection
 * @param fromReport a skills publish report listing skills to include, if any
 * @param skills the references of further skills to include
 * @param reportPath where to write the publish report, if wanted
 */
public record SkillCollectionPushArguments(
        ContainerRef ref,
        String name,
        @Nullable String description,
        List<String> additionalTags,
        Map<String, String> annotations,
        @Nullable Path fromReport,
        List<String> skills,
        @Nullable Path reportPath
) {

    public SkillCollectionPushArguments {
        Assert.notNull(ref, "ref cannot be null");
        Assert.hasText(name, "name cannot be null or empty");
        additionalTags = additionalTags != null ? List.copyOf(additionalTags) : List.of();
        annotations = annotations != null ? Map.copyOf(annotations) : Map.of();
        skills = skills != null ? List.copyOf(skills) : List.of();
    }

}
