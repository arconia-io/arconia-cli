package io.arconia.cli.docs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the command reference in the documentation matches the command definitions.
 */
class CliReferenceTests {

    private static final Path REFERENCE_DIRECTORY = Path.of("docs/modules/ROOT/pages", CliReferenceGenerator.REFERENCE_DIRECTORY);

    @Test
    void referenceIsUpToDate(@TempDir Path directory) throws IOException {
        CliReferenceGenerator.generate(directory);

        List<String> generatedPages = pages(directory);
        assertThat(generatedPages).isNotEmpty();
        assertThat(pages(REFERENCE_DIRECTORY))
                .as("Pages in %s. Run './gradlew generateCliReference' to update them", REFERENCE_DIRECTORY)
                .isEqualTo(generatedPages);

        for (String page : generatedPages) {
            assertThat(REFERENCE_DIRECTORY.resolve(page))
                    .as("%s. Run './gradlew generateCliReference' to update it", page)
                    .hasSameTextualContentAs(directory.resolve(page));
        }
    }

    private static List<String> pages(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".adoc")).sorted().toList();
        }
    }

}
