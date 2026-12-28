package io.arconia.cli.image;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import io.arconia.cli.build.BuildArguments;
import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.ProcessExecutor;
import io.arconia.cli.utils.IoUtils;

/**
 * Builds container images using a Dockerfile or Containerfile and the container runtime of the user.
 */
public class DockerfileRunner {

    /**
     * Where a Dockerfile or Containerfile is looked for in a project, in order of preference.
     */
    private static final List<String> DOCKERFILE_LOCATIONS = List.of(
            "Containerfile",
            "Dockerfile",
            "src/main/podman/Containerfile",
            "src/main/podman/Dockerfile",
            "src/main/docker/Containerfile",
            "src/main/docker/Dockerfile");

    private final CliConsole console;
    private final BuildToolRunner buildToolRunner;
    private final Path projectPath;
    private final OciRuntime ociRuntime;

    public DockerfileRunner(CliConsole console, OciRuntime ociRuntime) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(ociRuntime, "ociRuntime cannot be null");
        this.console = console;
        this.buildToolRunner = BuildToolRunner.create(console, List.of());
        this.projectPath = IoUtils.getProjectPath();
        this.ociRuntime = ociRuntime;
    }

    public void call(List<String> command) {
        Assert.notEmpty(command, "command cannot be null or empty");
        int exitCode = ProcessExecutor.execute(console, projectPath, command, Map.of());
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
        var command = constructImageCommand(imageName, dockerfilePath);
        call(command);
    }

    @Nullable
    private File getImageToolExecutable() {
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

        for (String location : DOCKERFILE_LOCATIONS) {
            Path candidate = projectPath.resolve(location);
            if (candidate.toFile().isFile()) {
                console.verbose("Dockerfile/Containerfile: %s".formatted(candidate));
                return candidate;
            }
        }

        throw new CliException("Cannot find Dockerfile or Containerfile at any of the supported locations");
    }

    private List<String> constructImageCommand(String imageName, Path dockerfilePath) {
        List<String> command = new ArrayList<>();

        command.add(getImageToolExecutable().getAbsolutePath());

        command.add("build");

        command.add("--tag");
        command.add(imageName);

        command.add("--file");
        command.add(dockerfilePath.toFile().getAbsolutePath());

        command.add(projectPath.toFile().getAbsolutePath());

        return command;
    }

}
