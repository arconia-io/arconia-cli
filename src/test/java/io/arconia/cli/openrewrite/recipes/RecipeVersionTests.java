package io.arconia.cli.openrewrite.recipes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link RecipeVersion}.
 */
class RecipeVersionTests {

    @ParameterizedTest
    @CsvSource({ "4.1,4,1", "4.1.2,4,1", "1.0.0-M3,1,0", "4.1-SNAPSHOT,4,1", "0.21.3-SNAPSHOT,0,21", "' 4.1 ',4,1" })
    void parsesMajorAndMinor(String version, String major, String minor) {
        assertThat(RecipeVersion.parse(version, "Spring Boot")).isEqualTo(new RecipeVersion(major, minor));
    }

    @ParameterizedTest
    @ValueSource(strings = { "4", "v4.1", "latest.release", "pineapple", "4.x", "", ".1", "4." })
    void rejectsVersionsWithoutMajorAndMinorNumbers(String version) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> RecipeVersion.parse(version, "Spring Boot"))
                .withMessageContaining("Invalid Spring Boot version '%s'".formatted(version))
                .withMessageContaining("Expected <major>.<minor>");
    }

    @Test
    void rejectsMissingVersion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> RecipeVersion.parse(null, "Arconia"))
                .withMessageContaining("Invalid Arconia version");
    }

}
