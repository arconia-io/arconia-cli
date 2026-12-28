package io.arconia.cli.core;

/**
 * Signals that a command was invoked incorrectly, in a way the command-line parser cannot detect
 * (e.g. a combination of options that is not allowed).
 */
public final class CliUsageException extends RuntimeException {

    public CliUsageException(String message) {
        super(message);
    }

}
