package io.arconia.cli.core;

import java.util.List;

/**
 * Console used by the CLI to report progress, results, and errors to the user.
 * <p>
 * It decouples the application logic from the framework used to parse commands
 * and from the terminal, so that it can be replaced in tests.
 */
public interface CliConsole {

    /**
     * Whether verbose output has been requested.
     */
    boolean isVerbose();

    /**
     * Prints the given messages, one per line.
     */
    void info(String... messages);

    /**
     * Prints the given messages, one per line, only when verbose output has been requested.
     */
    void verbose(String... messages);

    /**
     * Prints the given error message.
     */
    void error(String message);

    /**
     * Prints the given warning: something the user should know about that does not stop the command.
     */
    void warn(String message);

    /**
     * Prints an empty line.
     */
    void newLine();

    /**
     * Prints the given data as a table, with each line prefixed by {@code indent} spaces.
     *
     * @param headers the column header labels
     * @param rows the data rows; each inner list must have the same size as {@code headers}
     * @param indent number of leading spaces to prepend to each line
     */
    void table(List<String> headers, List<List<String>> rows, int indent);

    /**
     * Prints the given data as a table.
     *
     * @param headers the column header labels
     * @param rows the data rows; each inner list must have the same size as {@code headers}
     */
    default void table(List<String> headers, List<List<String>> rows) {
        table(headers, rows, 0);
    }

}
