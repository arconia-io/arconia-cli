package io.arconia.cli.image;

import java.util.ArrayList;
import java.util.List;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.build.BuildArguments;
import io.arconia.cli.build.BuildImageArguments;
import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.image.MultiArchImagePublisher.PlatformImage;

/**
 * Builds container images using Buildpacks, through the Spring Boot plugin of the build tool.
 */
public class BuildpacksRunner {

    private final BuildToolRunner buildToolRunner;
    private final CliConsole console;

    public BuildpacksRunner(CliConsole console, List<String> additionalParameters) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");
        this.console = console;
        this.buildToolRunner = BuildToolRunner.create(console, additionalParameters);
    }

    /**
     * Builds the image. When several platforms are requested, one image is built and pushed
     * for each of them, and a multi-arch index referencing them is pushed under the image name.
     */
    public void build(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");

        BuildImageArguments imageArguments = buildArguments.buildImageArguments();
        if (imageArguments == null || imageArguments.imagePlatforms().size() <= 1) {
            buildToolRunner.imageBuild(buildArguments);
            return;
        }

        // Check everything before building anything: each platform takes minutes to build and is pushed right away.
        List<PlatformImage> platformImages = platformImages(imageArguments);

        console.info("Building images for %d platforms: %s".formatted(platformImages.size(),
                String.join(", ", platformImages.stream().map(PlatformImage::platformString).toList())));

        List<PlatformImage> pushedImages = new ArrayList<>();
        for (PlatformImage platformImage : platformImages) {
            console.newLine();
            console.info("Building image for platform %s (%d/%d): %s".formatted(platformImage.platformString(),
                    pushedImages.size() + 1, platformImages.size(), platformImage.imageRef()));
            try {
                // The application and the Buildpacks cache are cleaned once, before the first image.
                boolean first = pushedImages.isEmpty();
                buildToolRunner.imageBuild(BuildArguments.builder()
                        .clean(first && buildArguments.clean())
                        .offline(buildArguments.offline())
                        .buildImageArguments(imageArguments.forPlatform(platformImage.imageRef(), platformImage.platformString(), first))
                        .build());
            }
            catch (CliException ex) {
                throw new CliException("%s (platform %s).%s".formatted(ex.getMessage(), platformImage.platformString(), describe(pushedImages)), ex);
            }
            pushedImages.add(platformImage);
        }

        console.newLine();
        console.info("Pushed platform images:");
        pushedImages.forEach(pushed -> console.info("  %s (%s)".formatted(pushed.imageRef(), pushed.platformString())));
        console.newLine();

        // The index is pushed with the credentials of the local container tools (e.g. 'podman login'),
        // not the ones the build tool used to push the images.
        new MultiArchImagePublisher(ArtifactRegistry.create(), console).publish(imageArguments.imageName(), pushedImages);
    }

    private static List<PlatformImage> platformImages(BuildImageArguments imageArguments) {
        String imageName = imageArguments.imageName();
        if (!StringUtils.hasText(imageName)) {
            throw new CliUsageException("--image-name is required to build an image for several platforms.");
        }
        if (!imageArguments.publishImage()) {
            throw new CliUsageException("--publish-image is required to build an image for several platforms: "
                    + "the image of each platform is pushed to the registry, where the multi-arch index is created.");
        }
        try {
            return imageArguments.imagePlatforms().stream()
                    .distinct()
                    .map(platform -> new PlatformImage(ImagePlatformUtils.platformSpecificImageName(imageName, platform), platform))
                    .toList();
        }
        catch (IllegalArgumentException ex) {
            throw new CliUsageException(ex.getMessage());
        }
    }

    private static String describe(List<PlatformImage> pushedImages) {
        if (pushedImages.isEmpty()) {
            return "";
        }
        return " Already pushed: %s.".formatted(String.join(", ", pushedImages.stream().map(PlatformImage::imageRef).toList()));
    }

}
