package io.arconia.cli.command.rewrite;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Mixin;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.openrewrite.OpenRewriteRunner;

/**
 * Lists the OpenRewrite recipes available to a Java application.
 */
@CommandDefinition(
    name = "discover",
    description = "Discover available OpenRewrite recipes.",
    generateHelp = true
)
public class RewriteDiscoverCommand extends BaseCommand {

    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        var openRewriteRunner = new OpenRewriteRunner(console, passthroughOptions.getParams());
        openRewriteRunner.rewriteDiscover();
    }

}
