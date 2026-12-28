package io.arconia.cli.command.update;

import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.openrewrite.recipes.UpdateRecipe;

/**
 * Base class for the commands updating a Java project by running an OpenRewrite recipe.
 */
public abstract class BaseUpdateCommand extends BaseCommand {

    @Option(name = "dry-run", hasValue = false, description = "Show what would change without modifying the project")
    public boolean dryRun;

    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        UpdateRecipe recipe = recipe();

        // Check the values given to the command before looking at the project.
        String recipeName = checkUsage(() -> recipe.recipeName(targetVersion()));

        BuildToolRunner buildToolRunner = BuildToolRunner.create(console, passthroughOptions.getParams());
        if (recipe.buildTool() != null && recipe.buildTool() != buildToolRunner.getBuildTool()) {
            throw new CliException("This project uses %s: there is no %s to update.".formatted(
                    displayName(buildToolRunner), recipe.product()));
        }

        buildToolRunner.rewriteRun(RewriteArguments.builder()
            .dryRun(dryRun)
            .rewriteRecipeName(recipeName)
            .rewriteRecipeLibrary(recipe.library())
            .rewriteRecipeVersion(recipe.libraryVersion())
            .build());
    }

    /**
     * The recipe performing the update.
     */
    protected abstract UpdateRecipe recipe();

    /**
     * The version to update to, for the recipes that depend on it.
     */
    @Nullable
    protected String targetVersion() {
        return null;
    }

    private static String displayName(BuildToolRunner buildToolRunner) {
        return switch (buildToolRunner.getBuildTool()) {
            case GRADLE -> "Gradle";
            case MAVEN -> "Maven";
        };
    }

}
