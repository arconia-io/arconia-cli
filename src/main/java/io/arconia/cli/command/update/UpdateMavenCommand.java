package io.arconia.cli.command.update;

import org.aesh.command.CommandDefinition;

import io.arconia.cli.openrewrite.recipes.UpdateRecipe;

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
    protected UpdateRecipe recipe() {
        return UpdateRecipe.MAVEN;
    }

}
