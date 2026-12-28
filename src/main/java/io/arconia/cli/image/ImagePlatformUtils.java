package io.arconia.cli.image;

import land.oras.Platform;
import org.springframework.util.Assert;

/**
 * Utilities for the platforms of container images (e.g. {@code linux/amd64}).
 */
public final class ImagePlatformUtils {

    private ImagePlatformUtils() {}

    /**
     * Parses a platform given as {@code os/architecture} or {@code os/architecture/variant}.
     *
     * @throws IllegalArgumentException if the platform has a different format
     */
    public static Platform parsePlatform(String platformString) {
        Assert.hasText(platformString, "platformString cannot be null or empty");

        String[] parts = platformString.split("/", -1);
        for (String part : parts) {
            if (part.isBlank()) {
                throw invalidPlatform(platformString);
            }
        }
        return switch (parts.length) {
            case 2 -> Platform.of(parts[0], parts[1]);
            case 3 -> Platform.of(parts[0], parts[1], parts[2]);
            default -> throw invalidPlatform(platformString);
        };
    }

    /**
     * Returns the name of the image built for one platform as part of a multi-arch build:
     * the image name with the platform appended to its tag. For example,
     * {@code ghcr.io/org/app:1.0} for {@code linux/arm64} gives {@code ghcr.io/org/app:1.0-linux-arm64}.
     *
     * @throws IllegalArgumentException if the image name has no tag or the platform is not valid
     */
    public static String platformSpecificImageName(String imageName, String platformString) {
        Assert.hasText(imageName, "imageName cannot be null or empty");
        parsePlatform(platformString);

        if (imageName.contains("@")) {
            throw new IllegalArgumentException(
                    "Image name '%s' must have a tag instead of a digest for multi-arch builds".formatted(imageName));
        }
        int tagSeparator = imageName.lastIndexOf(':');
        if (tagSeparator < 0 || tagSeparator < imageName.lastIndexOf('/')) {
            throw new IllegalArgumentException(
                    "Image name '%s' must include a tag (e.g. myregistry/myapp:1.0) for multi-arch builds".formatted(imageName));
        }
        return "%s-%s".formatted(imageName, platformString.replace('/', '-'));
    }

    private static IllegalArgumentException invalidPlatform(String platformString) {
        return new IllegalArgumentException(
                "Invalid platform '%s'. Expected os/architecture or os/architecture/variant (e.g. linux/amd64)".formatted(platformString));
    }

}
