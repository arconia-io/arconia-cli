package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.openrewrite.recipes.UpdateRecipe;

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
    protected UpdateRecipe recipe() {
        return UpdateRecipe.GRADLE;
    }

}
