package io.arconia.cli.utils;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * Utility methods for interacting with Git.
 */
public final class GitUtils {

    private static final Pattern HTTP_CREDENTIALS = Pattern.compile("^(https?://)[^/@]*@", Pattern.CASE_INSENSITIVE);

    private GitUtils() {}

    /**
     * Returns the current Git commit SHA (short form) for the given directory,
     * or {@code null} if the directory is not inside a Git repository.
     */
    @Nullable
    public static String getRevision(@Nullable Path workingDir) {
        return executeGitCommand(resolveDir(workingDir), "rev-parse", "--short", "HEAD");
    }

    /**
     * Returns the remote "origin" URL for the given directory,
     * or {@code null} if not available.
     * <p>
     * Credentials embedded in the URL (as CI systems often do, e.g.
     * {@code https://x-access-token:<token>@github.com/org/repo.git}) are removed,
     * since the URL ends up in published metadata.
     */
    @Nullable
    public static String getRemoteUrl(@Nullable Path workingDir) {
        String remoteUrl = executeGitCommand(resolveDir(workingDir), "remote", "get-url", "origin");
        return remoteUrl != null ? stripCredentials(remoteUrl) : null;
    }

    /**
     * Removes the user name and password from an HTTP(S) URL.
     * Other forms (e.g. {@code git@github.com:org/repo.git}) are returned as they are,
     * since their user part is not a secret.
     */
    public static String stripCredentials(String url) {
        Assert.notNull(url, "url cannot be null");
        return HTTP_CREDENTIALS.matcher(url).replaceFirst("$1");
    }

    /**
     * Returns the files Git knows about in the given directory, as paths relative to it:
     * tracked files, plus new files that are not ignored.
     *
     * @return the files, or {@code null} if the directory is not inside a Git repository
     */
    @Nullable
    public static List<Path> listFiles(Path directory) {
        Assert.notNull(directory, "directory cannot be null");
        String output = runGit(directory.toFile(), "ls-files", "--cached", "--others", "--exclude-standard", "-z");
        if (output == null) {
            return null;
        }
        return Arrays.stream(output.split("\u0000"))
                .filter(file -> !file.isEmpty())
                .map(Path::of)
                .toList();
    }

    /**
     * Runs a Git command and returns the first line of its output,
     * or {@code null} if the command fails or prints nothing.
     */
    @Nullable
    private static String executeGitCommand(File workingDir, String... args) {
        String output = runGit(workingDir, args);
        if (output == null || output.isBlank()) {
            return null;
        }
        return output.strip().lines().findFirst().map(String::strip).orElse(null);
    }

    /**
     * Runs a Git command and returns its standard output, or {@code null} if Git
     * is not available or the command fails (e.g. outside a Git repository).
     * <p>
     * Git is looked up on the PATH, like the other tools the CLI delegates to.
     */
    @Nullable
    private static String runGit(File workingDir, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(Arrays.asList(args));
        try {
            Process process = new ProcessBuilder(command)
                    .directory(workingDir)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return process.waitFor() == 0 ? output : null;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private static File resolveDir(@Nullable Path workingDir) {
        return workingDir != null ? workingDir.toFile() : IoUtils.getWorkingDirectory().toFile();
    }

}
