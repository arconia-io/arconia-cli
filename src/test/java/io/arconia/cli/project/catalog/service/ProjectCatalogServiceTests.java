package io.arconia.cli.project.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import land.oras.Registry;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCatalogService}.
 */
class ProjectCatalogServiceTests {

    private ProjectCatalogService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new ProjectCatalogService(Registry.builder().build(), new TestConsole());
    }

    @Test
    void whenRegistryIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCatalogService(null, new TestConsole()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registry cannot be null");
    }

    @Test
    void whenConsoleIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCatalogService(Registry.builder().build(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("console cannot be null");
    }

    @Test
    void addCatalogThrowsWhenCatalogNameIsNull() {
        assertThatThrownBy(() -> service.addCatalog(null, "ghcr.io/org/catalogs/spring-templates:1.0.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void addCatalogThrowsWhenCatalogNameIsEmpty() {
        assertThatThrownBy(() -> service.addCatalog("", "ghcr.io/org/catalogs/spring-templates:1.0.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void addCatalogThrowsWhenCatalogRefIsNull() {
        assertThatThrownBy(() -> service.addCatalog("spring-templates", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogRef cannot be null or empty");
    }

    @Test
    void addCatalogThrowsWhenCatalogRefIsEmpty() {
        assertThatThrownBy(() -> service.addCatalog("spring-templates", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogRef cannot be null or empty");
    }

    @Test
    void removeCatalogThrowsWhenCatalogNameIsNull() {
        assertThatThrownBy(() -> service.removeCatalog(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void removeCatalogThrowsWhenCatalogNameIsEmpty() {
        assertThatThrownBy(() -> service.removeCatalog(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void updateCatalogThrowsWhenCatalogNameIsNull() {
        assertThatThrownBy(() -> service.updateCatalog(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void updateCatalogThrowsWhenCatalogNameIsEmpty() {
        assertThatThrownBy(() -> service.updateCatalog(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void listCatalogThrowsWhenCatalogNameIsNull() {
        assertThatThrownBy(() -> service.listCatalog(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

    @Test
    void listCatalogThrowsWhenCatalogNameIsEmpty() {
        assertThatThrownBy(() -> service.listCatalog(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catalogName cannot be null or empty");
    }

}
