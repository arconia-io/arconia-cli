package io.arconia.cli.testsupport;

import java.util.List;

import io.arconia.cli.core.CliConsole;

/**
 * A {@link CliConsole} that records what is printed, for use in tests.
 */
public final class TestConsole implements CliConsole {

    private final boolean verbose;
    private final StringBuilder out = new StringBuilder();
    private final StringBuilder err = new StringBuilder();

    public TestConsole() {
        this(false);
    }

    public TestConsole(boolean verbose) {
        this.verbose = verbose;
    }

    /**
     * Everything printed as regular output so far.
     */
    public String out() {
        return out.toString();
    }

    /**
     * Everything printed as error output so far.
     */
    public String err() {
        return err.toString();
    }

    /**
     * Discards everything recorded so far.
     */
    public void clear() {
        out.setLength(0);
        err.setLength(0);
    }

    @Override
    public boolean isVerbose() {
        return verbose;
    }

    @Override
    public void info(String... messages) {
        for (var message : messages) {
            out.append(message).append(System.lineSeparator());
        }
    }

    @Override
    public void verbose(String... messages) {
        if (verbose) {
            info(messages);
        }
    }

    @Override
    public void warn(String message) {
        err.append("Warning: ").append(message).append(System.lineSeparator());
    }

    @Override
    public void error(String message) {
        err.append(message).append(System.lineSeparator());
    }

    @Override
    public void newLine() {
        out.append(System.lineSeparator());
    }

    @Override
    public void table(List<String> headers, List<List<String>> rows, int indent) {
        String prefix = " ".repeat(Math.max(indent, 0));
        out.append(prefix).append(String.join("  ", headers)).append(System.lineSeparator());
        for (var row : rows) {
            out.append(prefix).append(String.join("  ", row)).append(System.lineSeparator());
        }
    }

}
