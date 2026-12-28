package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;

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

    @Option(name = "to-version", required = true, completeFallback = CompletionFallback.NONE,
            description = "Arconia target version, as <major>.<minor> (e.g. 4.1). A patch version or qualifier is ignored")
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
