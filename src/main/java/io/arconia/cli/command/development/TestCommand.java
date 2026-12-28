package io.arconia.cli.command.development;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;

import io.arconia.cli.build.BuildArguments;
import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.PassthroughOptions;
import io.arconia.cli.core.CliConsole;

/**
 * Runs the tests of a Java application.
 */
@CommandDefinition(
    name = "test",
    description = "Run tests for a Java application.",
    helpGroup = "Development",
    generateHelp = true
)
public class TestCommand extends BaseCommand {

    @Option(name = "clean", hasValue = false, description = "Perform a clean build")
    public boolean clean;

    @Option(name = "native", hasValue = false, description = "Run tests in native mode")
    public boolean nativeBuild;

    @Option(name = "offline", hasValue = false, description = "Perform the build offline")
    public boolean offline;


    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        var buildToolRunner = BuildToolRunner.create(console, passthroughOptions.getParams());
        var buildArguments = BuildArguments.builder()
            .clean(clean)
            .nativeBuild(nativeBuild)
            .offline(offline)
            .build();
        buildToolRunner.test(buildArguments);
    }

}
