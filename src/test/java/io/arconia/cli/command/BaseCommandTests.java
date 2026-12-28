package io.arconia.cli.command;

import org.aesh.AeshRuntimeRunner;
import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.CliUsageException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BaseCommand} and {@link BaseGroupCommand}.
 */
@ExtendWith(OutputCaptureExtension.class)
class BaseCommandTests {

    @Test
    void whenCommandSucceedsThenResultsOnStandardOutput(CapturedOutput output) {
        int exitCode = run("group", "greet");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Hello!");
        assertThat(output.getErr()).isEmpty();
    }

    @Test
    void whenNotVerboseThenNoVerboseOutput(CapturedOutput output) {
        run("group", "greet");

        assertThat(output.getErr()).doesNotContain("Greeting");
    }

    @Test
    void whenVerboseAfterCommandThenVerboseOutputOnStandardError(CapturedOutput output) {
        int exitCode = run("group", "greet", "--verbose");

        assertThat(exitCode).isZero();
        assertThat(output.getErr()).contains("Greeting");
        assertThat(output.getOut()).contains("Hello!").doesNotContain("Greeting");
    }

    @Test
    void whenVerboseBeforeCommandThenInheritedByNestedCommand(CapturedOutput output) {
        run("--verbose", "group", "greet");

        assertThat(output.getErr()).contains("Greeting");
    }

    @Test
    void whenVerboseOnGroupThenInheritedByNestedCommand(CapturedOutput output) {
        run("group", "--verbose", "greet");

        assertThat(output.getErr()).contains("Greeting");
    }

    @Test
    void whenDebugThenVerbose(CapturedOutput output) {
        run("group", "greet", "--debug");

        assertThat(output.getErr()).contains("Greeting");
    }

    @Test
    void whenExpectedFailureThenErrorWithoutDetails(CapturedOutput output) {
        int exitCode = run("fail");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Something went wrong").doesNotContain("--verbose").doesNotContain("Usage:");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenFailureWithCauseThenHintAboutVerbose(CapturedOutput output) {
        int exitCode = run("fail", "--with-cause");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("Something went wrong")
                .contains("Run the command again with --verbose for more details.")
                .doesNotContain("IllegalStateException");
    }

    @Test
    void whenFailureWithCauseAndVerboseThenStackTrace(CapturedOutput output) {
        int exitCode = run("fail", "--with-cause", "--verbose");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("Something went wrong")
                .contains("java.lang.IllegalStateException: the cause")
                .doesNotContain("Run the command again");
    }

    @Test
    void whenUnexpectedFailureThenErrorAndHints(CapturedOutput output) {
        int exitCode = run("fail", "--unexpected");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("Unexpected error: boom")
                .contains("Run the command again with --verbose for more details.")
                .contains(BaseCommand.ISSUES_URL);
    }

    @Test
    void whenArtifactNotFoundInRegistryThenExplain(CapturedOutput output) {
        int exitCode = run("fail", "--registry-status", "404");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("could not find the requested artifact (HTTP 404)")
                .contains("Run the command again with --verbose for more details.")
                .doesNotContain("Unexpected error")
                .doesNotContain(BaseCommand.ISSUES_URL);
    }

    @Test
    void whenRegistryDeniesAccessThenExplain(CapturedOutput output) {
        int exitCode = run("fail", "--registry-status", "401");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("denied access (HTTP 401)").doesNotContain("Unexpected error");
    }

    @Test
    void whenRegistryCannotBeReachedThenSaySo(CapturedOutput output) {
        int exitCode = run("fail", "--registry-status", "-1");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("Cannot reach the OCI registry").doesNotContain("HTTP -1");
    }

    @Test
    void whenRegistryAnswersUnexpectedlyThenDoNotBlameTheNetwork(CapturedOutput output) {
        int exitCode = run("fail", "--registry-status", "0");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("The OCI registry returned something unexpected: Expected index")
                .doesNotContain("Cannot reach");
    }

    @Test
    void whenOtherRegistryFailureThenReportStatus(CapturedOutput output) {
        int exitCode = run("fail", "--registry-status", "500");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr()).contains("The request to the OCI registry failed (HTTP 500)");
    }

    @Test
    void whenUsageFailureThenUsageErrorAndHint(CapturedOutput output) {
        int exitCode = run("fail", "--usage");

        assertThat(exitCode).isEqualTo(2);
        assertThat(output.getErr())
                .contains("Error: Wrong combination of options")
                .contains("Try 'fail --help' for more information.");
        assertThat(output.getOut()).isEmpty();
    }

    @Test
    void whenGroupWithoutSubcommandThenShowHelp(CapturedOutput output) {
        int exitCode = run("group");

        assertThat(exitCode).isZero();
        assertThat(output.getOut()).contains("Usage: test group").contains("greet").doesNotContain("\u001B[");
    }

    @Test
    void whenInvalidValueThenErrorWithoutBugReportHint(CapturedOutput output) {
        int exitCode = run("fail", "--invalid-value");

        assertThat(exitCode).isEqualTo(1);
        assertThat(output.getErr())
                .contains("Error: Invalid reference 'not a reference'")
                .contains("Run the command again with --verbose for more details.")
                .doesNotContain("Unexpected error")
                .doesNotContain(BaseCommand.ISSUES_URL);
    }

    private static int run(String... args) {
        return AeshRuntimeRunner.builder().command(RootCommand.class).args(args).execute().getExitCode();
    }

    @CommandDefinition(name = "test", description = "Test", generateHelp = true,
            groupCommands = { GroupCommand.class, FailCommand.class })
    public static class RootCommand extends BaseGroupCommand {}

    @CommandDefinition(name = "group", description = "Group", generateHelp = true, groupCommands = { GreetCommand.class })
    public static class GroupCommand extends BaseGroupCommand {}

    @CommandDefinition(name = "greet", description = "Greet", generateHelp = true)
    public static class GreetCommand extends BaseCommand {

        @Override
        protected void run(CliConsole console, CommandInvocation invocation) {
            console.verbose("Greeting");
            console.info("Hello!");
        }

    }

    @CommandDefinition(name = "fail", description = "Fail", generateHelp = true)
    public static class FailCommand extends BaseCommand {

        @org.aesh.command.option.Option(name = "with-cause", hasValue = false)
        public boolean withCause;

        @org.aesh.command.option.Option(name = "unexpected", hasValue = false)
        public boolean unexpected;

        @org.aesh.command.option.Option(name = "usage", hasValue = false)
        public boolean usage;

        @org.aesh.command.option.Option(name = "registry-status")
        public Integer registryStatus;

        @org.aesh.command.option.Option(name = "invalid-value", hasValue = false)
        public boolean invalidValue;

        @Override
        protected void run(CliConsole console, CommandInvocation invocation) {
            if (invalidValue) {
                throw new IllegalArgumentException("Invalid reference 'not a reference'");
            }
            if (registryStatus != null && registryStatus == -1) {
                throw new land.oras.exception.OrasException("Unable to create HTTP request", new java.net.ConnectException("Connection refused"));
            }
            if (registryStatus != null && registryStatus == 0) {
                throw new land.oras.exception.OrasException("Expected index but got application/vnd.oci.image.manifest.v1+json");
            }
            if (registryStatus != null) {
                throw new land.oras.exception.OrasException(registryStatus, "Response code: " + registryStatus);
            }
            if (usage) {
                throw new CliUsageException("Wrong combination of options");
            }
            if (unexpected) {
                throw new IllegalStateException("boom");
            }
            if (withCause) {
                throw new CliException("Something went wrong", new IllegalStateException("the cause"));
            }
            throw new CliException("Something went wrong");
        }

    }

}
