package io.arconia.cli.project;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import land.oras.Registry;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCreator}.
 */
class ProjectCreatorTests {

    private ProjectCreator creator;

    @BeforeEach
    void setUp() {
        creator = new ProjectCreator(Registry.builder().build(), new TestConsole());
    }

    @Test
    void whenRegistryIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCreator(null, new TestConsole()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registry cannot be null");
    }

    @Test
    void whenConsoleIsNullThenThrow() {
        assertThatThrownBy(() -> new ProjectCreator(Registry.builder().build(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("console cannot be null");
    }

    @Test
    void createThrowsWhenArgumentsIsNull() {
        assertThatThrownBy(() -> creator.create(null, "ghcr.io/org/templates/my-template:1.0.0", Path.of("/projects")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("arguments cannot be null");
    }

    @Test
    void createThrowsWhenTemplateNameIsNull() {
        ProjectCreateArguments arguments = ProjectCreateArguments.builder()
                .name("my-app")
                .group("io.example")
                .build();

        assertThatThrownBy(() -> creator.create(arguments, null, Path.of("/projects")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("templateName cannot be null or empty");
    }

    @Test
    void createThrowsWhenTemplateNameIsEmpty() {
        ProjectCreateArguments arguments = ProjectCreateArguments.builder()
                .name("my-app")
                .group("io.example")
                .build();

        assertThatThrownBy(() -> creator.create(arguments, "", Path.of("/projects")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("templateName cannot be null or empty");
    }

    @Test
    void createThrowsWhenTargetParentDirectoryIsNull() {
        ProjectCreateArguments arguments = ProjectCreateArguments.builder()
                .name("my-app")
                .group("io.example")
                .build();

        assertThatThrownBy(() -> creator.create(arguments, "ghcr.io/org/templates/my-template:1.0.0", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("targetParentDirectory cannot be null");
    }

}
