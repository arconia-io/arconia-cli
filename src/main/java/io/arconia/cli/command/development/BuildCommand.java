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
 * Builds a Java application.
 */
@CommandDefinition(
    name = "build",
    description = "Build a Java application.",
    helpGroup = "Development",
    generateHelp = true
)
public class BuildCommand extends BaseCommand {

    @Option(name = "clean", hasValue = false, description = "Perform a clean build")
    public boolean clean;

    @Option(name = "skip-tests", hasValue = false, description = "Skip tests")
    public boolean skipTests;

    @Option(name = "native", hasValue = false, description = "Perform a native build")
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
            .skipTests(skipTests)
            .nativeBuild(nativeBuild)
            .offline(offline)
            .build();
        buildToolRunner.build(buildArguments);
    }

}
