package io.arconia.cli.project;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectCreateArguments}.
 */
class ProjectCreateArgumentsTests {

    @Test
    void givenValuesAreKept() {
        var arguments = ProjectCreateArguments.of("my-app", "My application", "io.example", "io.example.app");

        assertThat(arguments).isEqualTo(new ProjectCreateArguments("my-app", "My application", "io.example", "io.example.app"));
    }

    @Test
    void descriptionDefaultsToTheName() {
        assertThat(ProjectCreateArguments.of("my-app", null, "io.example", null).description()).isEqualTo("my-app");
        assertThat(ProjectCreateArguments.of("my-app", " ", "io.example", null).description()).isEqualTo("my-app");
    }

    @ParameterizedTest
    @CsvSource({
            "demo, com.example, com.example.demo",
            "my-app, com.example, com.example.myapp",
            "My.App_2, com.example, com.example.my.app_2",
            "2048, com.example, com.example._2048",
            "demo, com.my-company, com.mycompany.demo",
    })
    void packageNameDefaultsToAValidPackageFromGroupAndName(String name, String group, String expectedPackageName) {
        assertThat(ProjectCreateArguments.of(name, null, group, null).packageName()).isEqualTo(expectedPackageName);
    }

    @ParameterizedTest
    @ValueSource(strings = { "com.example.my-app", "com..example", "1com.example", "com.example.", "com example" })
    void invalidPackageNameIsRejected(String packageName) {
        assertThatThrownBy(() -> ProjectCreateArguments.of("demo", null, "com.example", packageName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a valid Java package name");
    }

    @ParameterizedTest
    @ValueSource(strings = { "com example", "com/example", "\"com\"", "-com" })
    void invalidGroupIsRejected(String group) {
        assertThatThrownBy(() -> ProjectCreateArguments.of("demo", null, group, "com.example"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a valid group ID");
    }

    @Test
    void descriptionWithLineBreakIsRejected() {
        assertThatThrownBy(() -> ProjectCreateArguments.of("demo", "one\ntwo", "com.example", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("single line");
    }

    @Test
    void nameAndGroupAreRequired() {
        assertThatThrownBy(() -> ProjectCreateArguments.of("", null, "com.example", null))
                .hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> ProjectCreateArguments.of("demo", null, null, null))
                .hasMessageContaining("group cannot be null or empty");
    }

}
