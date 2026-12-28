package io.arconia.cli.artifact;

/**
 * Settings for connecting to an OCI registry.
 */
public interface RegistrySettings {

    /**
     * Whether to call the OCI registry over HTTP instead of HTTPS.
     */
    boolean registryInsecure();

    /**
     * Whether to allow TLS connections without validating certificates.
     */
    boolean registrySkipTlsVerify();

}
