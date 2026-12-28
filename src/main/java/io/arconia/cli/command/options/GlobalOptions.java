package io.arconia.cli.command.options;

import org.aesh.command.option.Option;

/**
 * Options available to every command.
 */
public class GlobalOptions {

    private static final String HELP_GROUP = "Global options";

    @Option(name = "verbose", hasValue = false, inherited = true, helpGroup = HELP_GROUP,
            description = "Show what the CLI is doing and full error details")
    public boolean verbose;

    @Option(name = "debug", hasValue = false, inherited = true, helpGroup = HELP_GROUP,
            description = "Like --verbose, plus diagnostic logs")
    public boolean debug;

    public boolean isVerbose() {
        return verbose || debug || isEnabled("ARCONIA_VERBOSE") || isDebug();
    }

    public boolean isDebug() {
        return debug || isEnabled("ARCONIA_DEBUG");
    }

    private static boolean isEnabled(String environmentVariable) {
        String value = System.getenv(environmentVariable);
        return value != null && !value.isBlank() && !value.equals("0") && !value.equalsIgnoreCase("false");
    }

}
