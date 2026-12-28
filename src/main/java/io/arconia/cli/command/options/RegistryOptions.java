package io.arconia.cli.command.options;

import org.aesh.command.option.Option;

import io.arconia.cli.artifact.RegistrySettings;

/**
 * Options for connecting to an OCI registry.
 */
public class RegistryOptions implements RegistrySettings {

    private static final String HELP_GROUP = "Registry options";

    @Option(name = "registry-insecure", hasValue = false, helpGroup = HELP_GROUP,
            description = "Call the OCI registry over HTTP instead of HTTPS")
    public boolean registryInsecure;

    @Option(name = "registry-skip-tls-verify", hasValue = false, helpGroup = HELP_GROUP,
            description = "Allow TLS connections without validating certificates")
    public boolean registrySkipTlsVerify;

    @Override
    public boolean registryInsecure() {
        return registryInsecure;
    }

    @Override
    public boolean registrySkipTlsVerify() {
        return registrySkipTlsVerify;
    }

}
