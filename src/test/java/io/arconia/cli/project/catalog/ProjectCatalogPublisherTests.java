package io.arconia.cli.project.catalog;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import land.oras.Registry;

import io.arconia.cli.testsupport.TestConsole;
import io.arconia.cli.core.CliException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCatalogPublisher}.
 */
class ProjectCatalogPublisherTests {

    private ProjectCatalogPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new ProjectCatalogPublisher(Registry.builder().build(), new TestConsole());
    }

    @Test
    void whenRegistryIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCatalogPublisher(null, new TestConsole()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registry cannot be null");
    }

    @Test
    void whenConsoleIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCatalogPublisher(Registry.builder().build(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("console cannot be null");
    }

    @Test
    void publishThrowsWhenArgumentsIsNull() {
        assertThatThrownBy(() -> publisher.publish(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("arguments cannot be null");
    }

    @Test
    void publishThrowsWhenNeitherProjectsNorFromReportIsSpecified() {
        ProjectCatalogPushArguments args = ProjectCatalogPushArguments.builder()
                .ref("ghcr.io/org/catalogs/spring-templates")
                .tag("1.0.0")
                .name("spring-templates")
                .description("A test catalog")
                .annotations(Map.of())
                .build();

        assertThatThrownBy(() -> publisher.publish(args))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("No templates specified");
    }

}
