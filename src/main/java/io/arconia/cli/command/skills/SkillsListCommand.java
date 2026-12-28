package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillsLockfile;
import io.arconia.cli.utils.IoUtils;

/**
 * Lists the agent skills installed in a project.
 */
@CommandDefinition(
    name = "list",
    aliases = "ls",
    description = "List installed agent skills.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsListCommand extends BaseCommand {

    private static final List<String> TABLE_HEADERS = List.of("NAME", "VERSION", "SOURCE", "PATHS");

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        Path projectRoot = IoUtils.getProjectPath(path);

        SkillsLockfile lockfile;
        try {
            lockfile = SkillsLockfile.load(projectRoot);
        }
        catch (IOException ex) {
            throw new CliException("Failed to read %s: %s".formatted(SkillsLockfile.FILENAME, ex.getMessage()), ex);
        }

        if (lockfile.skills().isEmpty()) {
            console.info("No skills installed. Use 'arconia skills add' or 'arconia skills install' to get started.");
            return;
        }

        console.info("Installed skills (%d):".formatted(lockfile.skills().size()));
        console.newLine();
        console.table(TABLE_HEADERS, toRows(lockfile));
    }

    private static List<List<String>> toRows(SkillsLockfile lockfile) {
        List<List<String>> rows = new ArrayList<>();
        for (SkillsLockfile.LockfileEntry entry : lockfile.skills()) {
            List<String> paths = new ArrayList<>();
            paths.add(entry.path());
            if (entry.additionalPaths() != null) {
                paths.addAll(entry.additionalPaths());
            }
            rows.add(List.of(
                    entry.name(),
                    entry.source().tag(),
                    entry.source().registry() + "/" + entry.source().repository(),
                    String.join(", ", paths)));
        }
        return rows;
    }

}
