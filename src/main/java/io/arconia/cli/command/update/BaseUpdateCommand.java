package io.arconia.cli.command.update;

import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.openrewrite.OpenRewriteRunner;
import io.arconia.cli.openrewrite.UpdateArguments;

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
        // Check the values given to the command before looking at the project.
        String recipeName = checkUsage(this::recipeName);

        var openRewriteRunner = new OpenRewriteRunner(console, passthroughOptions.getParams());
        var updateArguments = UpdateArguments.builder()
            .dryRun(dryRun)
            .rewriteRecipeName(recipeName)
            .rewriteRecipeLibrary(recipeLibrary())
            .build();
        openRewriteRunner.update(updateArguments);
    }

    /**
     * The name of the OpenRewrite recipe performing the update.
     */
    protected abstract String recipeName();

    /**
     * The Maven coordinates of the library containing the OpenRewrite recipe.
     */
    protected abstract String recipeLibrary();

}
