package io.arconia.cli.command.image;

import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import io.arconia.cli.build.BuildArguments;
import io.arconia.cli.build.BuildImageArguments;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.image.BuildpacksRunner;

/**
 * Packages a Spring Boot application as a container image using Buildpacks.
 */
@CommandDefinition(
    name = "buildpacks",
    description = "Package a Spring Boot application as a container image using Buildpacks.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class ImageBuildBuildpacksCommand extends BaseCommand {

    @Option(shortName = 't', name = "image-name", description = "Name of the image to build (e.g. ghcr.io/arconia-io/configuration-service)")
    @Nullable
    public String imageName;

    @Option(name = "builder-image", description = "Name of the Buildpacks Builder image to use (e.g. docker.io/paketobuildpacks/builder-noble-java-tiny)")
    @Nullable
    public String builderImage;

    @Option(name = "run-image", description = "Name of the Buildpacks Run image to use (e.g. docker.io/paketobuildpacks/ubuntu-noble-run-tiny)")
    @Nullable
    public String runImage;

    @Option(name = "clean-cache", hasValue = false, description = "Clean the Buildpacks local cache before building")
    public boolean cleanCache;

    @Option(name = "publish-image", hasValue = false, description = "Publish the generated image to an OCI registry")
    public boolean publishImage;

    @OptionList(name = "image-platform",
                description = "Platform for the image to build (e.g. linux/amd64). Repeat the option or separate values with commas to build a multi-arch image, which requires --image-name with a tag and --publish-image. Defaults to the platform of the host machine")
    @Nullable
    public List<String> imagePlatforms;

    @Option(name = "clean", hasValue = false, description = "Perform a clean build")
    public boolean clean;

    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        if (publishImage && !StringUtils.hasText(imageName)) {
            throw new CliUsageException("--publish-image requires --image-name, including the registry to publish to.");
        }

        var buildpacksRunner = new BuildpacksRunner(console, passthroughOptions.getParams());
        var buildArguments = BuildArguments.builder()
            .buildImageArguments(BuildImageArguments.builder()
                .imageName(imageName)
                .builderImage(builderImage)
                .runImage(runImage)
                .cleanCache(cleanCache)
                .publishImage(publishImage)
                .imagePlatforms(imagePlatforms)
                .build())
            .clean(clean)
            .build();
        buildpacksRunner.build(buildArguments);
    }

}
