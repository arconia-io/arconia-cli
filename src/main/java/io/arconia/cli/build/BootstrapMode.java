package io.arconia.cli.build;

/**
 * The mode an application is bootstrapped in, passed to it through an environment variable.
 */
public enum BootstrapMode {

    DEV,
    TEST;

    public static final String ENV_VAR_KEY = "ARCONIA_BOOTSTRAP_MODE";

}
