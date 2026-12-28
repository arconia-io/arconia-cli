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
 * Runs a Spring Boot application in dev mode.
 */
@CommandDefinition(
    name = "dev",
    description = "Run a Spring Boot application in dev mode.",
    helpGroup = "Development",
    generateHelp = true
)
public class DevCommand extends BaseCommand {

    @Option(name = "clean", hasValue = false, description = "Perform a clean build")
    public boolean clean;

    @Option(name = "offline", hasValue = false, description = "Perform the build offline")
    public boolean offline;

    @Option(shortName = 't', name = "test", hasValue = false, description = "Run from the test classpath")
    public boolean test;


    @Mixin
    public PassthroughOptions passthroughOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        var buildToolRunner = BuildToolRunner.create(console, passthroughOptions.getParams());
        var buildArguments = BuildArguments.builder()
            .clean(clean)
            .offline(offline)
            .testClasspath(test)
            .build();
        buildToolRunner.dev(buildArguments);
    }

}
