package io.arconia.cli.core;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.aesh.AeshRuntimeRunner;
import org.aesh.AeshRuntimeRunner.AnsiMode;
import org.aesh.terminal.tty.TtyDetect;
import org.aesh.util.table.Table;

import org.springframework.util.Assert;

/**
 * A {@link CliConsole} writing to the standard streams of the process.
 * <p>
 * Results go to the standard output so that they can be piped to other tools.
 * Errors and verbose details go to the standard error. Colors are used only
 * when the target stream is a terminal, following the same rules as Aesh
 * ({@code NO_COLOR}, {@code FORCE_COLOR}).
 */
public final class TerminalConsole implements CliConsole {

    private static final String RESET = "\u001B[0m";
    private static final String BOLD_RED = "\u001B[1;31m";
    private static final String FAINT = "\u001B[2m";
    private static final int TABLE_MAX_WIDTH = 200;

    private final PrintStream out;
    private final PrintStream err;
    private final boolean verbose;
    private final boolean errColors;

    public TerminalConsole(PrintStream out, PrintStream err, boolean verbose, boolean errColors) {
        Assert.notNull(out, "out cannot be null");
        Assert.notNull(err, "err cannot be null");
        this.out = out;
        this.err = err;
        this.verbose = verbose;
        this.errColors = errColors;
    }

    /**
     * Creates a console for the standard streams of the process.
     */
    public static TerminalConsole system(boolean verbose) {
        boolean errColors = AeshRuntimeRunner.resolveAnsiColors(AnsiMode.AUTO, TtyDetect::isStderrTty, System::getenv);
        return new TerminalConsole(System.out, System.err, verbose, errColors);
    }

    @Override
    public boolean isVerbose() {
        return verbose;
    }

    @Override
    public void info(String... messages) {
        for (var message : messages) {
            out.println(message);
        }
        out.flush();
    }

    @Override
    public void verbose(String... messages) {
        if (verbose) {
            for (var message : messages) {
                err.println(style(FAINT, message));
            }
            err.flush();
        }
    }

    @Override
    public void warn(String message) {
        err.println("Warning: %s".formatted(message));
        err.flush();
    }

    @Override
    public void error(String message) {
        err.println(style(BOLD_RED, "Error: %s".formatted(message)));
        err.flush();
    }

    /**
     * Prints the stack trace of the given exception to the standard error.
     */
    public void stackTrace(Throwable throwable) {
        var stackTrace = new StringWriter();
        throwable.printStackTrace(new PrintWriter(stackTrace));
        err.println(style(FAINT, stackTrace.toString().stripTrailing()));
        err.flush();
    }

    /**
     * Prints a hint to the standard error.
     */
    public void hint(String message) {
        err.println(message);
        err.flush();
    }

    @Override
    public void newLine() {
        out.println();
        out.flush();
    }

    @Override
    public void table(List<String> headers, List<List<String>> rows, int indent) {
        Assert.notEmpty(headers, "headers cannot be empty");
        Assert.notNull(rows, "rows cannot be null");

        List<Function<List<String>, Object>> accessors = new ArrayList<>();
        for (int i = 0; i < headers.size(); i++) {
            int column = i;
            accessors.add(row -> column < row.size() && row.get(column) != null ? row.get(column) : "");
        }

        String table = Table.render(TABLE_MAX_WIDTH, rows, headers, accessors);
        String prefix = " ".repeat(Math.max(indent, 0));
        table.lines().forEach(line -> out.println((prefix + line).stripTrailing()));
        out.flush();
    }

    private String style(String code, String text) {
        return errColors ? code + text + RESET : text;
    }

}
