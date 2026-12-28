package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.openrewrite.recipes.ArconiaRecipe;

/**
 * Updates a Java project to a new Arconia Framework version.
 */
@CommandDefinition(
    name = "framework",
    description = "Update a Java project to a new Arconia Framework version.",
    generateHelp = true
)
public class UpdateFrameworkCommand extends BaseUpdateCommand {

    @Option(name = "to-version", completeFallback = CompletionFallback.NONE, description = "Arconia target version")
    @Nullable
    public String toVersion;

    @Override
    protected String recipeName() {
        return ArconiaRecipe.computeRecipeLibrary(toVersion);
    }

    @Override
    protected String recipeLibrary() {
        return ArconiaRecipe.RECIPE_LIBRARY;
    }

}
