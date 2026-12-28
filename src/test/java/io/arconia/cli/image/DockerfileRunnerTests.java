package io.arconia.cli.image;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import io.arconia.cli.core.CliException;
import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DockerfileRunner}.
 */
@DisabledOnOs(OS.WINDOWS)
class DockerfileRunnerTests {

    private final DockerfileRunner runner = new DockerfileRunner(new TestConsole(), List.of(), OciRuntime.DOCKER);

    @Test
    void whenCommandSucceedsThenNoFailure() {
        assertThatCode(() -> runner.call(List.of("sh", "-c", "exit 0"))).doesNotThrowAnyException();
    }

    @Test
    void whenCommandFailsThenFailWithItsExitCode() {
        assertThatThrownBy(() -> runner.call(List.of("sh", "-c", "exit 7")))
                .isInstanceOf(CliException.class)
                .hasMessage("Container image build failed with exit code 7");
    }

}
