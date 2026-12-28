package io.arconia.cli;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ImportRuntimeHints;

import io.arconia.cli.aot.ArconiaCliRuntimeHints;
import io.arconia.cli.command.ArconiaCliRunner;

@SpringBootApplication
@ImportRuntimeHints(ArconiaCliRuntimeHints.class)
public class ArconiaCli implements CommandLineRunner, ExitCodeGenerator {

    private int exitCode;

    @Override
    public void run(String... args) {
        exitCode = ArconiaCliRunner.run(args);
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    public static void main(String[] args) {
        var application = new SpringApplication(ArconiaCli.class);
        // The arguments belong to the CLI commands. Without this, Spring Boot would also read them
        // as configuration properties (e.g. '--debug' or '--name=demo').
        application.setAddCommandLineProperties(false);
        System.exit(SpringApplication.exit(application.run(args)));
    }

}
