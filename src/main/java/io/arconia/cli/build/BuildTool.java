package io.arconia.cli.build;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * The build tools supported by the CLI.
 */
public enum BuildTool {

    GRADLE("settings.gradle", "settings.gradle.kts", "build.gradle", "build.gradle.kts"),
    MAVEN("pom.xml");

    private final List<String> buildFiles;

    BuildTool(String... buildFiles) {
        this.buildFiles = List.of(buildFiles);
    }

    /**
     * Detects the build tool of the project in the given directory from its build files.
     * When both Gradle and Maven files are present, Gradle is used.
     *
     * @return the build tool, or {@code null} if the directory contains no known build file
     */
    @Nullable
    public static BuildTool detectFromProjectPath(Path projectPath) {
        Assert.notNull(projectPath, "projectPath cannot be null");
        for (BuildTool buildTool : values()) {
            if (buildTool.buildFiles.stream().anyMatch(buildFile -> Files.isRegularFile(projectPath.resolve(buildFile)))) {
                return buildTool;
            }
        }
        return null;
    }

}
