package io.arconia.cli.openrewrite.recipes;

public final class SpringBootRecipe {

    public static final String RECIPE_LIBRARY = "io.arconia.migrations:rewrite-spring";

    private SpringBootRecipe() {}

    public static String computeRecipeLibrary(String version) {
        RecipeVersion recipeVersion = RecipeVersion.parse(version, "Spring Boot");
        return "io.arconia.rewrite.spring.boot" + recipeVersion.major() + ".UpgradeSpringBoot_" + recipeVersion.major() + "_" + recipeVersion.minor();
    }

}
