package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;

import io.arconia.cli.openrewrite.recipes.SpringAiRecipe;

/**
 * Updates a Java project to a new Spring AI version.
 */
@CommandDefinition(
    name = "spring-ai",
    description = "Update a Java project to a new Spring AI version.",
    generateHelp = true
)
public class UpdateSpringAiCommand extends BaseUpdateCommand {

    @Option(name = "to-version", required = true, completeFallback = CompletionFallback.NONE,
            description = "Spring AI target version, as <major>.<minor> (e.g. 4.1). A patch version or qualifier is ignored")
    public String toVersion;

    @Override
    protected String recipeName() {
        return SpringAiRecipe.computeRecipeLibrary(toVersion);
    }

    @Override
    protected String recipeLibrary() {
        return SpringAiRecipe.RECIPE_LIBRARY;
    }

}
