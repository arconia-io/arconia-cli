package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;

import io.arconia.cli.openrewrite.recipes.SpringBootRecipe;

/**
 * Updates a Java project to a new Spring Boot version.
 */
@CommandDefinition(
    name = "spring-boot",
    description = "Update a Java project to a new Spring Boot version.",
    generateHelp = true
)
public class UpdateSpringBootCommand extends BaseUpdateCommand {

    @Option(name = "to-version", required = true, completeFallback = CompletionFallback.NONE,
            description = "Spring Boot target version, as <major>.<minor> (e.g. 4.1). A patch version or qualifier is ignored")
    public String toVersion;

    @Override
    protected String recipeName() {
        return SpringBootRecipe.computeRecipeLibrary(toVersion);
    }

    @Override
    protected String recipeLibrary() {
        return SpringBootRecipe.RECIPE_LIBRARY;
    }

}
