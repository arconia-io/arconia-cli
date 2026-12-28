package io.arconia.cli.project;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import land.oras.Registry;

import io.arconia.cli.testsupport.TestConsole;

import static org.assertj.core.api.Assertions.assertThat;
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
        ProjectCreateArguments arguments = ProjectCreateArguments.of("my-app", null, "io.example", null);

        assertThatThrownBy(() -> creator.create(arguments, null, Path.of("/projects")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("templateName cannot be null or empty");
    }

    @Test
    void createThrowsWhenTemplateNameIsEmpty() {
        ProjectCreateArguments arguments = ProjectCreateArguments.of("my-app", null, "io.example", null);

        assertThatThrownBy(() -> creator.create(arguments, "", Path.of("/projects")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("templateName cannot be null or empty");
    }

    @Test
    void createThrowsWhenTargetParentDirectoryIsNull() {
        ProjectCreateArguments arguments = ProjectCreateArguments.of("my-app", null, "io.example", null);

        assertThatThrownBy(() -> creator.create(arguments, "ghcr.io/org/templates/my-template:1.0.0", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("targetParentDirectory cannot be null");
    }

    // -- renderRecipe --

    private static final String RECIPE_TEMPLATE = """
            recipeList:
              - org.openrewrite.java.ChangePackage:
                  oldPackageName: "${{oldPackageName}}"
                  newPackageName: "${{packageName}}"
              - org.openrewrite.xml.ChangeTagValue:
                  elementName: /project/groupId
                  newValue: "${{group}}"
              - org.openrewrite.xml.ChangeTagValue:
                  elementName: /project/name
                  newValue: "${{name}}"
              - org.openrewrite.xml.ChangeTagValue:
                  elementName: /project/description
                  newValue: "${{description}}"
              - org.openrewrite.text.FindAndReplace:
                  find: "^(\\\\s*description\\\\s*=\\\\s*)['\\"].*?['\\"]"
                  replace: "$1\\"${{gradleDescription}}\\""
            """;

    @Test
    void renderRecipeKeepsADescriptionWithSpecialCharactersIntact() throws Exception {
        String description = "My app: a \"demo\" that costs $5 \\ more # not a comment";
        var arguments = ProjectCreateArguments.of("my-app", description, "io.example", null);

        String recipe = ProjectCreator.renderRecipe(RECIPE_TEMPLATE, arguments, "com.example.template");

        var recipes = new tools.jackson.dataformat.yaml.YAMLMapper().readTree(recipe).get("recipeList");
        assertThat(recipes.get(0).get("org.openrewrite.java.ChangePackage").get("oldPackageName").asString()).isEqualTo("com.example.template");
        assertThat(recipes.get(0).get("org.openrewrite.java.ChangePackage").get("newPackageName").asString()).isEqualTo("io.example.myapp");
        assertThat(recipes.get(1).get("org.openrewrite.xml.ChangeTagValue").get("newValue").asString()).isEqualTo("io.example");
        assertThat(recipes.get(2).get("org.openrewrite.xml.ChangeTagValue").get("newValue").asString()).isEqualTo("my-app");
        assertThat(recipes.get(3).get("org.openrewrite.xml.ChangeTagValue").get("newValue").asString()).isEqualTo(description);

        // The Gradle replacement is applied as a regular expression: it must produce a valid string literal.
        var findAndReplace = recipes.get(4).get("org.openrewrite.text.FindAndReplace");
        String buildFile = "description = 'Template description'".replaceAll(
                findAndReplace.get("find").asString(), findAndReplace.get("replace").asString());
        assertThat(buildFile).isEqualTo("description = \"My app: a \\\"demo\\\" that costs \\$5 \\\\ more # not a comment\"");
    }

    @Test
    void theShippedRecipeHasNoUnknownPlaceholder() throws Exception {
        String template;
        try (var resource = getClass().getClassLoader().getResourceAsStream("recipes/project-customization.yml")) {
            template = new String(resource.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }

        String recipe = ProjectCreator.renderRecipe(template, ProjectCreateArguments.of("my-app", "It's \"mine\": 100%", "io.example", null), "com.example");

        assertThat(recipe).doesNotContain("${{");
        assertThat(new tools.jackson.dataformat.yaml.YAMLMapper().readTree(recipe).get("recipeList").size()).isGreaterThan(5);
    }

}
