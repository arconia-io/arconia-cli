package io.arconia.cli.command.image;

import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.image.DockerfileRunner;
import io.arconia.cli.image.OciRuntime;

/**
 * Packages a Spring Boot application as a container image using a Dockerfile or Containerfile.
 */
@CommandDefinition(
    name = "dockerfile",
    aliases = "containerfile",
    description = "Package a Spring Boot application as a container image using a Dockerfile or Containerfile.",
    generateHelp = true
)
public class ImageBuildDockerfileCommand extends BaseCommand {

    @Option(shortName = 't', name = "image-name", required = true, completeFallback = CompletionFallback.NONE,
            description = "Name of the image to build (e.g. ghcr.io/arconia-io/configuration-service)")
    public String imageName;

    @Option(shortName = 'f', name = "dockerfile", aliases = "containerfile",
            description = "The path to the Dockerfile or Containerfile to use for building the container image")
    @Nullable
    public String dockerfile;

    @Option(name = "oci-runtime",
            description = "The OCI runtime to use. Podman is preferred if available")
    @Nullable
    public OciRuntime ociRuntime;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        var resolvedRuntime = ociRuntime != null ? ociRuntime : OciRuntime.detect();
        console.verbose("OCI runtime: %s".formatted(resolvedRuntime.getExecutableName()));
        var dockerfileRunner = new DockerfileRunner(console, List.of(), resolvedRuntime);
        dockerfileRunner.build(imageName, dockerfile);
    }

}
