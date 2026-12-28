package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.openrewrite.recipes.MavenRecipe;

/**
 * Updates a Java project to the latest Maven version.
 */
@CommandDefinition(
    name = "maven",
    description = "Update a Java project to the latest Maven version.",
    generateHelp = true
)
public class UpdateMavenCommand extends BaseUpdateCommand {

    @Override
    protected String recipeName() {
        return MavenRecipe.RECIPE_NAME;
    }

    @Override
    protected String recipeLibrary() {
        return MavenRecipe.RECIPE_LIBRARY;
    }

}
