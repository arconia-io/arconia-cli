package io.arconia.cli.core;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TerminalConsole}.
 */
class TerminalConsoleTests {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @Test
    void infoGoesToStandardOutput() {
        console(false, false).info("one", "two");

        assertThat(out()).isEqualTo("one%ntwo%n".formatted());
        assertThat(err()).isEmpty();
    }

    @Test
    void errorGoesToStandardError() {
        console(false, false).error("failed");

        assertThat(err()).isEqualTo("Error: failed%n".formatted());
        assertThat(out()).isEmpty();
    }

    @Test
    void whenNotVerboseThenVerboseMessagesAreSkipped() {
        console(false, false).verbose("details");

        assertThat(out()).isEmpty();
        assertThat(err()).isEmpty();
    }

    @Test
    void whenVerboseThenVerboseMessagesGoToStandardError() {
        var console = console(true, false);

        console.verbose("details");

        assertThat(console.isVerbose()).isTrue();
        assertThat(err()).isEqualTo("details%n".formatted());
        assertThat(out()).isEmpty();
    }

    @Test
    void whenColorsThenErrorsAreStyled() {
        console(false, true).error("failed");

        assertThat(err()).startsWith("\u001B[1;31m").contains("failed").endsWith("\u001B[0m%n".formatted());
    }

    @Test
    void stackTraceGoesToStandardError() {
        console(true, false).stackTrace(new IllegalStateException("boom"));

        assertThat(err()).contains("java.lang.IllegalStateException: boom").contains("at ");
        assertThat(out()).isEmpty();
    }

    @Test
    void tableGoesToStandardOutput() {
        console(false, false).table(List.of("NAME", "TYPE"), List.of(List.of("server-http", "service"), List.of("cli", "tool")), 2);

        assertThat(out().lines())
                .hasSize(6)
                .allSatisfy(line -> assertThat(line).startsWith("  "))
                .anySatisfy(line -> assertThat(line).contains("NAME").contains("TYPE"))
                .anySatisfy(line -> assertThat(line).containsSubsequence("server-http", "service"))
                .anySatisfy(line -> assertThat(line).containsSubsequence("cli", "tool"));
        assertThat(err()).isEmpty();
    }

    @Test
    void whenMissingCellThenTableRendersEmptyCell() {
        console(false, false).table(List.of("NAME", "TYPE"), List.of(List.of("cli")));

        assertThat(out()).contains("cli");
    }

    @Test
    void newLineGoesToStandardOutput() {
        console(false, false).newLine();

        assertThat(out()).isEqualTo(System.lineSeparator());
    }

    private TerminalConsole console(boolean verbose, boolean colors) {
        return new TerminalConsole(new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), verbose, colors);
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

}
