package io.arconia.cli.artifact;

import org.junit.jupiter.api.Test;

import land.oras.Registry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ArtifactRegistry}.
 */
class ArtifactRegistryTests {

    @Test
    void createDefaultRegistry() {
        Registry registry = ArtifactRegistry.create();

        assertThat(registry).isNotNull().isInstanceOf(Registry.class);
        assertThat(registry.isInsecure()).isFalse();
        assertThat(registry.getScheme()).isEqualTo("https");
    }

    @Test
    void createRegistryWithDefaultOptions() {
        var settings = registrySettings(false, false);

        Registry registry = ArtifactRegistry.create(settings);

        assertThat(registry).isNotNull().isInstanceOf(Registry.class);
        assertThat(registry.isInsecure()).isFalse();
        assertThat(registry.getScheme()).isEqualTo("https");
    }

    @Test
    void createRegistryWithInsecure() {
        var settings = registrySettings(true, false);

        Registry registry = ArtifactRegistry.create(settings);

        assertThat(registry).isNotNull();
        assertThat(registry.isInsecure()).isTrue();
        assertThat(registry.getScheme()).isEqualTo("http");
    }

    @Test
    void createRegistryWithSkipTlsVerify() {
        var settings = registrySettings(false, true);

        Registry registry = ArtifactRegistry.create(settings);

        assertThat(registry).isNotNull();
        assertThat(registry.isInsecure()).isFalse();
        assertThat(registry.getScheme()).isEqualTo("https");
    }

    @Test
    void createRegistryWithInsecureAndSkipTlsVerify() {
        var settings = registrySettings(true, true);

        Registry registry = ArtifactRegistry.create(settings);

        assertThat(registry).isNotNull();
        assertThat(registry.isInsecure()).isTrue();
        assertThat(registry.getScheme()).isEqualTo("http");
    }

    private static RegistrySettings registrySettings(boolean insecure, boolean skipTlsVerify) {
        return new RegistrySettings() {
            @Override
            public boolean registryInsecure() {
                return insecure;
            }

            @Override
            public boolean registrySkipTlsVerify() {
                return skipTlsVerify;
            }
        };
    }

}
