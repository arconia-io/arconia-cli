package io.arconia.cli.command.image;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.command.ArconiaCliRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the commands to work with container images.
 */
@ExtendWith(OutputCaptureExtension.class)
class ImageCommandsTests {

    @Test
    void imageHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image")
                .contains("build");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenImageWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image")
                .contains("build");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void imageBuildHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image build")
                .contains("buildpacks")
                .contains("dockerfile");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenImageBuildWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image build")
                .contains("buildpacks")
                .contains("dockerfile");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void buildpacksHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image build buildpacks")
                .contains("-t, --image-name")
                .contains("--builder-image")
                .contains("--run-image")
                .contains("--clean-cache")
                .contains("--publish-image")
                .contains("--image-platform")
                .contains("--clean")
                .contains("<param>")
                .contains("--verbose");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void dockerfileHelpOption(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "dockerfile", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image build dockerfile")
                .contains("-t, --image-name")
                .contains("-f, --dockerfile, --containerfile")
                .contains("--oci-runtime")
                .contains("docker, podman");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void containerfileAlias(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "containerfile", "--help");

        assertThat(exitCode).isZero();
        assertThat(output.getOut())
                .contains("Usage: arconia image build dockerfile");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenDockerfileWithoutImageNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "dockerfile");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--image-name is required").contains("Usage: arconia image build dockerfile");
    }

    @Test
    void whenInvalidOciRuntimeThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "dockerfile", "-t", "demo", "--oci-runtime", "nope");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("Invalid value 'nope'").contains("docker, podman");
    }

    @Test
    void whenPublishingWithoutImageNameThenUsageError(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "--publish-image");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--publish-image requires --image-name");
    }

    @Test
    void buildpacksNoLongerAcceptsSkipTests(CapturedOutput output) {
        int exitCode = ArconiaCliRunner.run("image", "build", "buildpacks", "--skip-tests");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr()).contains("--skip-tests");
    }

}
