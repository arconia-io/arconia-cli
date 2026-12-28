package io.arconia.cli.openrewrite.recipes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.io.ClassPathResource;

import io.arconia.cli.build.BuildTool;
import io.arconia.cli.openrewrite.OpenRewriteVersions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link UpdateRecipe}.
 */
class UpdateRecipeTests {

    @ParameterizedTest
    @CsvSource({
        "FRAMEWORK,0.21,io.arconia.rewrite.framework.UpgradeArconia_0_21",
        "FRAMEWORK,0.21.3-SNAPSHOT,io.arconia.rewrite.framework.UpgradeArconia_0_21",
        "SPRING_AI,2.0,io.arconia.rewrite.spring.ai.UpgradeSpringAi_2_0",
        "SPRING_AI,1.0.0-M3,io.arconia.rewrite.spring.ai.UpgradeSpringAi_1_0",
        "SPRING_BOOT,4.1,io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_1",
        "SPRING_BOOT,4.1.2,io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_1"
    })
    void recipeNameDependsOnMajorAndMinorOfTargetVersion(UpdateRecipe recipe, String targetVersion, String expected) {
        assertThat(recipe.requiresTargetVersion()).isTrue();
        assertThat(recipe.recipeName(targetVersion)).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(names = { "FRAMEWORK", "SPRING_AI", "SPRING_BOOT" })
    void whenTargetVersionIsMissingOrMalformedThenRecipeNameFails(UpdateRecipe recipe) {
        for (String targetVersion : new String[] { null, "", "pineapple", "21", "v4.1" }) {
            assertThatIllegalArgumentException()
                    .as(String.valueOf(targetVersion))
                    .isThrownBy(() -> recipe.recipeName(targetVersion))
                    .withMessageContaining("Invalid %s version".formatted(recipe.product()));
        }
    }

    @Test
    void buildToolRecipesDoNotDependOnTargetVersion() {
        assertThat(UpdateRecipe.GRADLE.requiresTargetVersion()).isFalse();
        assertThat(UpdateRecipe.GRADLE.recipeName(null)).isEqualTo("org.openrewrite.gradle.UpdateGradleWrapper");
        assertThat(UpdateRecipe.GRADLE.buildTool()).isEqualTo(BuildTool.GRADLE);
        assertThat(UpdateRecipe.MAVEN.recipeName(null)).isEqualTo("org.openrewrite.maven.UpdateMavenWrapper");
        assertThat(UpdateRecipe.MAVEN.buildTool()).isEqualTo(BuildTool.MAVEN);
    }

    @Test
    void openRewriteLibrariesArePinnedAndArconiaMigrationsUseLatest() {
        assertThat(UpdateRecipe.GRADLE.library()).isEqualTo("org.openrewrite:rewrite-gradle");
        assertThat(UpdateRecipe.GRADLE.libraryVersion()).isEqualTo(OpenRewriteVersions.CORE);
        assertThat(UpdateRecipe.MAVEN.libraryVersion()).isEqualTo(OpenRewriteVersions.CORE);

        for (UpdateRecipe recipe : new UpdateRecipe[] { UpdateRecipe.FRAMEWORK, UpdateRecipe.SPRING_AI, UpdateRecipe.SPRING_BOOT }) {
            assertThat(recipe.library()).startsWith("io.arconia.migrations:");
            assertThat(recipe.libraryVersion()).isNull();
            assertThat(recipe.buildTool()).isNull();
        }
    }

    @Test
    void gradleInitScriptPinsTheSameOpenRewriteCoreVersion() throws IOException {
        String initScript = new ClassPathResource("openrewrite/init-rewrite.gradle").getContentAsString(StandardCharsets.UTF_8);

        assertThat(initScript).contains("\"org.openrewrite:rewrite-java:%s\"".formatted(OpenRewriteVersions.CORE));
    }

}
