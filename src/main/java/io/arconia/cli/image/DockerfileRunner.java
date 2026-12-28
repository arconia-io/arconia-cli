package io.arconia.cli.image;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import io.arconia.cli.build.BuildArguments;
import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.ProcessExecutionRequest;
import io.arconia.cli.core.ProcessExecutor;
import io.arconia.cli.utils.IoUtils;

/**
 * {@link ImageToolRunner} implementation for building and managing container images using Dockerfiles.
 */
public class DockerfileRunner implements ImageToolRunner {

    private final CliConsole console;
    private final BuildToolRunner buildToolRunner;
    private final Path projectPath;
    private final OciRuntime ociRuntime;

    public DockerfileRunner(CliConsole console, List<String> additionalParameters, OciRuntime ociRuntime) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");
        Assert.notNull(ociRuntime, "ociRuntime cannot be null");
        this.console = console;
        this.buildToolRunner = BuildToolRunner.create(console, additionalParameters);
        this.projectPath = IoUtils.getProjectPath();
        this.ociRuntime = ociRuntime;
    }

    public void call(List<String> command) {
        Assert.notEmpty(command, "command cannot be null or empty");
        int exitCode = ProcessExecutor.execute(ProcessExecutionRequest.builder()
                        .command(command)
                        .targetDirectory(projectPath.toFile())
                        .console(console)
                        .build());
        if (exitCode != 0) {
            throw new CliException("Container image build failed with exit code %d".formatted(exitCode));
        }
    }

    public void build(String imageName, @Nullable String dockerfile) {
        Assert.hasText(imageName, "imageName cannot be null");

        // Check what the image build needs before spending time building the application.
        if (getImageToolExecutable() == null) {
            throw new CliException("Cannot find '%s' on the PATH. Install it, or choose another runtime with --oci-runtime."
                    .formatted(ociRuntime.getExecutableName()));
        }
        var dockerfilePath = getDockerfilePath(dockerfile);

        console.info("Building application...");
        console.newLine();
        buildToolRunner.build(BuildArguments.builder().skipTests(true).build());

        console.newLine();
        console.info("====================================");
        console.newLine();

        console.info("Building container image...");
        console.newLine();
        var command = constructImageCommand("build", imageName, dockerfilePath);
        call(command);
    }

    @Override
    public ImageBuildType getImageBuildType() {
        return ImageBuildType.DOCKERFILE;
    }

    @Override
    @Nullable
    public File getImageToolExecutable() {
        return IoUtils.getExecutable(ociRuntime.getExecutableName());
    }

    private Path getDockerfilePath(String dockerfile) {
        if (StringUtils.hasText(dockerfile)) {
            Path dockerfilePath = Path.of(dockerfile).toAbsolutePath();
            if (dockerfilePath.toFile().isFile()) {
                console.verbose("Dockerfile/Containerfile: %s".formatted(dockerfilePath));
                return dockerfilePath;
            }
            throw new CliException("Cannot find Dockerfile or Containerfile at the specified path: %s".formatted(dockerfile));
        }

        // Search for Dockerfile or Containerfile in supported locations
        List<Path> candidates = List.of(
            projectPath.resolve("Containerfile"),
            projectPath.resolve("Dockerfile"),
            projectPath.resolve("src/main/podman/Containerfile"),
            projectPath.resolve("src/main/podman/Dockerfile"),
            projectPath.resolve("src/main/docker/Containerfile"),
            projectPath.resolve("src/main/docker/Dockerfile")
        );

        for (Path candidate : candidates) {
            if (candidate.toFile().isFile()) {
                console.verbose("Dockerfile/Containerfile: %s".formatted(candidate));
                return candidate;
            }
        }

        throw new CliException("Cannot find Dockerfile or Containerfile at any of the supported locations");
    }

    private List<String> constructImageCommand(String action, String imageName, Path dockerfilePath) {
        List<String> command = new ArrayList<>();

        command.add(getImageToolExecutable().getAbsolutePath());

        command.add(action);

        command.add("--tag");
        command.add(imageName);

        command.add("--file");
        command.add(dockerfilePath.toFile().getAbsolutePath());

        command.add(projectPath.toFile().getAbsolutePath());

        return command;
    }

}
