package io.arconia.cli.artifact;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assumptions.assumeThat;

/**
 * Unit tests for {@link ArtifactContent}.
 */
class ArtifactContentTests {

    @TempDir
    Path directory;

    @Test
    void selectThrowsWhenDirectoryDoesNotExist() {
        assertThatIllegalArgumentException().isThrownBy(() -> ArtifactContent.select(directory.resolve("missing")));
    }

    @Test
    void whenNotInGitRepositoryThenWellKnownDirectoriesAreLeftOut() throws IOException {
        write("README.md");
        write("build.gradle");
        write("src/main/java/com/example/App.java");
        write(".git/config");
        write(".gradle/cache.bin");
        write(".idea/workspace.xml");
        write("node_modules/lib/index.js");
        write("build/libs/app.jar");
        write("target/classes/App.class");
        write("module/build/libs/module.jar");

        assertThat(select()).containsExactly("README.md", "build.gradle", "src/main/java/com/example/App.java");
    }

    @Test
    void sourceDirectoriesNamedLikeBuildOutputAreKept() throws IOException {
        write("src/main/java/com/example/build/Builder.java");
        write("src/main/java/com/example/target/Target.java");
        write("src/main/resources/out/template.txt");

        assertThat(select()).containsExactly(
                "src/main/java/com/example/build/Builder.java",
                "src/main/java/com/example/target/Target.java",
                "src/main/resources/out/template.txt");
    }

    @Test
    void environmentFilesAndReportsAreLeftOut() throws IOException {
        write(".env");
        write(".env.local");
        write("config/.env.production");
        write(".env.example");
        write(".DS_Store");
        write("template-push-report.json");
        write("template-catalog-push-report.json");
        write("publish-skills-report.json");
        write("publish-skills-collection-report.json");
        write("project.yml");

        assertThat(select()).containsExactly(".env.example", "project.yml");
    }

    @Test
    void whenInGitRepositoryThenIgnoredFilesAreLeftOut() throws IOException, InterruptedException {
        assumeThat(git("init", "--quiet")).isZero();
        write(".gitignore", "generated/\n*.log\n");
        write("README.md");
        write("src/main/java/com/example/App.java");
        write("generated/Output.java");
        write("debug.log");
        write(".env");
        write("template-push-report.json");

        assertThat(select()).containsExactly(".gitignore", "README.md", "src/main/java/com/example/App.java");
        assertThat(directory.resolve(".git")).exists();
    }

    @Test
    void whenTrackedFileWasDeletedThenItIsSkipped() throws IOException, InterruptedException {
        assumeThat(git("init", "--quiet")).isZero();
        write("README.md");
        write("removed.md");
        assumeThat(git("add", ".")).isZero();
        Files.delete(directory.resolve("removed.md"));

        assertThat(select()).containsExactly("README.md");
    }

    @Test
    void stageCopiesSelectedFilesUnderDirectoryName(@TempDir Path stagingParent) throws IOException {
        write("README.md", "# Template");
        Path wrapper = write("gradlew", "#!/bin/sh");
        wrapper.toFile().setExecutable(true);
        write("build/libs/app.jar");
        write(".git/config");

        Path staged = ArtifactContent.stage(directory, stagingParent);

        assertThat(staged).isEqualTo(stagingParent.resolve(directory.getFileName().toString()));
        assertThat(staged.resolve("README.md")).hasContent("# Template");
        assertThat(staged.resolve("gradlew")).isExecutable();
        assertThat(staged.resolve("build")).doesNotExist();
        assertThat(staged.resolve(".git")).doesNotExist();
        assertThat(directory.resolve("build/libs/app.jar")).exists();
    }

    private List<String> select() throws IOException {
        return ArtifactContent.select(directory).stream().map(path -> path.toString().replace('\\', '/')).toList();
    }

    private Path write(String file) throws IOException {
        return write(file, "content");
    }

    private Path write(String file, String content) throws IOException {
        Path path = directory.resolve(file);
        Files.createDirectories(path.getParent());
        return Files.writeString(path, content);
    }

    private int git(String... args) throws IOException, InterruptedException {
        String[] command = new String[args.length + 1];
        command[0] = "git";
        System.arraycopy(args, 0, command, 1, args.length);
        try {
            return new ProcessBuilder(command).directory(directory.toFile()).inheritIO().start().waitFor();
        }
        catch (IOException ex) {
            return -1;
        }
    }

}
