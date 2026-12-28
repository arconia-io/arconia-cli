package io.arconia.cli.command.rewrite;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.openrewrite.OpenRewriteRunner;
import io.arconia.cli.openrewrite.RewriteArguments;

/**
 * Runs an OpenRewrite recipe on a Java application.
 */
@CommandDefinition(
    name = "run",
    description = "Run an OpenRewrite recipe to migrate or refactor your Java application.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class RewriteRunCommand extends BaseCommand {

    @Option(name = "dry-run", hasValue = false, description = "Show what would change without modifying the project")
    public boolean dryRun;

    @Option(name = "recipe-name", required = true,
            description = "Name of the OpenRewrite recipe to run (e.g. 'io.arconia.rewrite.spring.ai.UpgradeSpringAi_1_0')")
    public String recipeName;

    @Option(name = "recipe-library", description = """
            Maven coordinates of the library containing the OpenRewrite recipe to run (e.g. 'io.arconia.migrations:rewrite-arconia').
            If not set, the OpenRewrite OSS and Arconia recipe libraries are used""")
    @Nullable
    public String recipeLibrary;

    @Option(name = "recipe-version", description = """
            Version of the library given with --recipe-library (e.g. '4.2.0').
            If not set, the latest available version is used""")
    @Nullable
    public String recipeVersion;

    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        if (StringUtils.hasText(recipeVersion) && !StringUtils.hasText(recipeLibrary)) {
            throw new CliUsageException("--recipe-version requires --recipe-library: the version applies to that library.");
        }

        var openRewriteRunner = new OpenRewriteRunner(console, passthroughOptions.getParams());
        var rewriteArgumentsBuilder = RewriteArguments.builder()
            .dryRun(dryRun)
            .rewriteRecipeName(recipeName);
        if (StringUtils.hasText(recipeLibrary)) {
            rewriteArgumentsBuilder.rewriteRecipeLibrary(recipeLibrary);
        }
        if (StringUtils.hasText(recipeVersion)) {
            rewriteArgumentsBuilder.rewriteRecipeVersion(recipeVersion);
        }
        openRewriteRunner.rewriteRun(rewriteArgumentsBuilder.build());
    }

}
