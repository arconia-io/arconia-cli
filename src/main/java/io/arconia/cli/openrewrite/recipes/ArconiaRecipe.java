package io.arconia.cli.openrewrite.recipes;

public final class ArconiaRecipe {

    public static final String RECIPE_LIBRARY = "io.arconia.migrations:rewrite-arconia";

    private static final String RECIPE_PREFIX = "io.arconia.rewrite.framework.UpgradeArconia_";

    private ArconiaRecipe() {}

    public static String computeRecipeLibrary(String version) {
        RecipeVersion recipeVersion = RecipeVersion.parse(version, "Arconia");
        return RECIPE_PREFIX + recipeVersion.major() + "_" + recipeVersion.minor();
    }

}
