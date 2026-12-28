package io.arconia.cli.openrewrite.recipes;

public final class SpringAiRecipe {

    public static final String RECIPE_LIBRARY = "io.arconia.migrations:rewrite-spring";

    private static final String RECIPE_PREFIX = "io.arconia.rewrite.spring.ai.UpgradeSpringAi_";

    private SpringAiRecipe() {}

    public static String computeRecipeLibrary(String version) {
        RecipeVersion recipeVersion = RecipeVersion.parse(version, "Spring AI");
        return RECIPE_PREFIX + recipeVersion.major() + "_" + recipeVersion.minor();
    }

}
