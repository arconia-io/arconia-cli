package io.arconia.cli.artifact;

import land.oras.Registry;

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

}
