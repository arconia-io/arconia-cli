package io.arconia.cli.artifact;

import java.io.IOException;
import java.nio.channels.UnresolvedAddressException;
import land.oras.Registry;
import land.oras.exception.OrasException;

import land.oras.policy.ContainersPolicy;

/**
 * Central factory for creating ORAS registry clients.
 */
public final class ArtifactRegistry {

    private ArtifactRegistry() {}

    /**
     * Creates an ORAS registry client with default settings.
     */
    public static Registry create() {
        return Registry.builder().defaults().build();
    }

    /**
     * Creates an ORAS registry client with the given settings.
     */
    public static Registry create(RegistrySettings settings) {
        return Registry.builder().defaults()
                .withInsecure(settings.registryInsecure())
                .withPolicy(ContainersPolicy.newPolicy())
                .withSkipTlsVerify(settings.registrySkipTlsVerify())
                .build();
    }

    /**
     * Whether a registry request failed because the registry could not be reached,
     * as opposed to the registry answering with an error or with something unexpected.
     */
    public static boolean isConnectionFailure(OrasException ex) {
        for (Throwable cause = ex.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException || cause instanceof UnresolvedAddressException) {
                return true;
            }
        }
        return false;
    }

}
