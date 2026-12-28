package io.arconia.cli.docs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;

import org.aesh.command.ArgumentsSection;
import org.aesh.command.DocFormat;
import org.aesh.command.HelpFeature;
import org.aesh.command.parser.CommandLineParserException;
import org.aesh.util.doc.DocumentationGenerator;

import io.arconia.cli.command.ArconiaCommand;

/**
 * Generates the command reference of the CLI documentation from the command definitions,
 * one AsciiDoc page per command.
 * <p>
 * Run it with {@code ./gradlew generateCliReference} after changing a command.
 */
public final class CliReferenceGenerator {

    /**
     * The directory of the generated pages, relative to the pages of the documentation module.
     */
    static final String REFERENCE_DIRECTORY = "reference";

    private CliReferenceGenerator() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Expected the path to the pages directory of the documentation module");
        }

        Path outputDirectory = Path.of(args[0]).resolve(REFERENCE_DIRECTORY);
        if (Files.isDirectory(outputDirectory)) {
            try (var files = Files.list(outputDirectory)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".adoc")).toList()) {
                    Files.delete(file);
                }
            }
        }
        generate(outputDirectory);
    }

    static void generate(Path outputDirectory) throws IOException {
        Files.createDirectories(outputDirectory);
        try {
            // Same help settings as the ones used when running the CLI, so that the reference matches the help.
            DocumentationGenerator.builder()
                    .helpDefaults(EnumSet.of(HelpFeature.SHOW_DEFAULT_VALUES, HelpFeature.DEFAULT_OPTIONS_FIRST))
                    .argumentsSectionDefault(ArgumentsSection.FIRST)
                    .commandClass(ArconiaCommand.class)
                    .outputDir(outputDirectory.toFile())
                    .crossRefPrefix(REFERENCE_DIRECTORY + "/")
                    .format(DocFormat.ASCIIDOC)
                    .generate();
        }
        catch (CommandLineParserException ex) {
            throw new IllegalStateException("Invalid command definition", ex);
        }
    }

}
