package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.openrewrite.recipes.GradleRecipe;

/**
 * Updates a Java project to the latest Gradle version.
 */
@CommandDefinition(
    name = "gradle",
    description = "Update a Java project to the latest Gradle version.",
    generateHelp = true
)
public class UpdateGradleCommand extends BaseUpdateCommand {

    @Override
    protected String recipeName() {
        return GradleRecipe.RECIPE_NAME;
    }

    @Override
    protected String recipeLibrary() {
        return GradleRecipe.RECIPE_LIBRARY;
    }

}
