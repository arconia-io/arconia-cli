package io.arconia.cli.artifact;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.util.Assert;

import io.arconia.cli.utils.GitUtils;

/**
 * Selects the files of a directory that belong in a published artifact.
 * <p>
 * Publishing a directory as it is would also publish files that were never meant to be shared:
 * the Git history, build output, IDE settings, local environment files.
 * <ul>
 *   <li>When the directory is in a Git repository, the content is what Git knows about:
 *       tracked files, plus new files that are not ignored.</li>
 *   <li>Otherwise, the content is everything except well-known directories for
 *       version control, build output, dependencies and IDE settings.</li>
 * </ul>
 * In both cases, local environment files and the reports written by the CLI are left out.
 */
public final class ArtifactContent {

    /**
     * Directories that are never part of an artifact.
     */
    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of(".git", ".gradle", ".idea", "node_modules");

    /**
     * Directories holding build output, left out unless they are part of the sources
     * (e.g. a Java package named "build").
     */
    private static final Set<String> BUILD_OUTPUT_DIRECTORIES = Set.of("build", "target", "out");

    private static final String SOURCES_DIRECTORY = "src";

    /**
     * Files that are never part of an artifact: operating system metadata and the reports written by the CLI.
     */
    private static final Set<String> EXCLUDED_FILES = Set.of(".DS_Store", "template-push-report.json",
            "template-catalog-push-report.json", "publish-skills-report.json", "publish-skills-collection-report.json");

    /**
     * Environment files that only document which variables exist, and are safe to share.
     */
    private static final Set<String> SHAREABLE_ENVIRONMENT_FILES = Set.of(".env.example", ".env.sample", ".env.template");

    private ArtifactContent() {}

    /**
     * Returns the files of the given directory that belong in a published artifact,
     * as sorted paths relative to the directory.
     */
    public static List<Path> select(Path directory) throws IOException {
        Assert.notNull(directory, "directory cannot be null");
        Assert.isTrue(Files.isDirectory(directory), "directory must be an existing directory");

        List<Path> gitFiles = GitUtils.listFiles(directory);
        List<Path> candidates = gitFiles != null && !gitFiles.isEmpty() ? gitFiles : walk(directory);

        return candidates.stream()
                .filter(file -> Files.exists(directory.resolve(file), LinkOption.NOFOLLOW_LINKS))
                .filter(file -> !Files.isDirectory(directory.resolve(file), LinkOption.NOFOLLOW_LINKS))
                .filter(ArtifactContent::isIncluded)
                .sorted()
                .toList();
    }

    /**
     * Copies the files of the given directory that belong in a published artifact
     * to a directory with the same name under {@code stagingParent}.
     *
     * @return the directory holding the copied files
     */
    public static Path stage(Path directory, Path stagingParent) throws IOException {
        Assert.notNull(stagingParent, "stagingParent cannot be null");

        Path source = directory.toAbsolutePath().normalize();
        Path staged = Files.createDirectories(stagingParent.resolve(source.getFileName().toString()));

        for (Path file : select(source)) {
            Path target = staged.resolve(file.toString());
            Files.createDirectories(target.getParent());
            Files.copy(source.resolve(file), target, StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS);
        }
        return staged;
    }

    private static List<Path> walk(Path directory) throws IOException {
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path visited, BasicFileAttributes attributes) {
                if (!visited.equals(directory) && !isIncluded(directory.relativize(visited).resolve("placeholder"))) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path visited, BasicFileAttributes attributes) {
                files.add(directory.relativize(visited));
                return FileVisitResult.CONTINUE;
            }
        });
        return files;
    }

    private static boolean isIncluded(Path relativeFile) {
        boolean insideSources = false;
        for (int i = 0; i < relativeFile.getNameCount() - 1; i++) {
            String directoryName = relativeFile.getName(i).toString();
            if (EXCLUDED_DIRECTORIES.contains(directoryName)) {
                return false;
            }
            if (!insideSources && BUILD_OUTPUT_DIRECTORIES.contains(directoryName)) {
                return false;
            }
            insideSources = insideSources || directoryName.equals(SOURCES_DIRECTORY);
        }

        String fileName = relativeFile.getFileName().toString();
        if (EXCLUDED_FILES.contains(fileName)) {
            return false;
        }
        boolean environmentFile = fileName.equals(".env") || fileName.startsWith(".env.");
        return !environmentFile || SHAREABLE_ENVIRONMENT_FILES.contains(fileName);
    }

}
