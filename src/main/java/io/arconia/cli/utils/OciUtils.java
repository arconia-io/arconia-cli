package io.arconia.cli.utils;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;

/**
 * Utility methods for working with OCI references.
 */
public final class OciUtils {

    public static final String DEFAULT_TAG = "latest";

    private OciUtils() {}

    /**
     * Extracts the repository base from an OCI reference by stripping the tag.
     * <p>
     * For example, {@code ghcr.io/org/skills/pull-request:1.2.0} becomes {@code ghcr.io/org/skills/pull-request}.
     */
    public static String extractRepoBase(String ref) {
        int colonIdx = ref.lastIndexOf(':');
        if (colonIdx > 0 && !ref.substring(colonIdx).contains("/")) {
            return ref.substring(0, colonIdx);
        }
        return ref;
    }

    /**
     * Returns the tag of an OCI reference, or {@code null} if it has none.
     */
    @Nullable
    public static String extractTag(String ref) {
        String repoBase = extractRepoBase(ref);
        return repoBase.length() < ref.length() ? ref.substring(repoBase.length() + 1) : null;
    }

    /**
     * Returns the reference to publish an artifact to, given a reference and a separate tag option.
     * The tag of the reference is used when it has one, then the tag option, then {@code latest}.
     *
     * @throws IllegalArgumentException if the reference has a digest, or the two tags are different
     */
    public static ContainerRef publishTarget(String ref, @Nullable String tag) {
        Assert.hasText(ref, "ref cannot be null or empty");
        if (ref.contains("@")) {
            throw new IllegalArgumentException("'%s' has a digest. Give a reference with a tag, or without one.".formatted(ref));
        }
        String refTag = extractTag(ref);
        if (StringUtils.hasText(refTag) && StringUtils.hasText(tag) && !refTag.equals(tag)) {
            throw new IllegalArgumentException(
                    "The reference '%s' has the tag '%s', but --tag is '%s'. Give the tag only once.".formatted(ref, refTag, tag));
        }
        String resolvedTag = StringUtils.hasText(refTag) ? refTag : StringUtils.hasText(tag) ? tag : DEFAULT_TAG;
        return ContainerRef.parse(extractRepoBase(ref)).withTag(resolvedTag);
    }

    /**
     * Checks that a reference names a repository only, without a tag or a digest.
     *
     * @throws IllegalArgumentException otherwise
     */
    public static String requireRepository(String ref, String optionName) {
        Assert.hasText(ref, "ref cannot be null or empty");
        if (ref.contains("@") || extractTag(ref) != null) {
            throw new IllegalArgumentException("%s must not have a tag or a digest: '%s'".formatted(optionName, ref));
        }
        return ref;
    }

}
