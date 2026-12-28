package io.arconia.cli.command.skills;

import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.core.CliConsole;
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
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        SkillsLockfile lockfile = SkillsLockfile.load(IoUtils.getProjectPath(path));
        if (lockfile.skills().isEmpty()) {
            console.info("No skills installed. Use 'arconia skills add' or 'arconia skills install' to get started.");
            return;
        }

        console.info("Installed skills (%d):".formatted(lockfile.skills().size()));
        console.newLine();
        console.table(TABLE_HEADERS, lockfile.skills().stream()
                .map(entry -> List.of(entry.name(), entry.source().tag(), entry.source().repositoryRef(), String.join(", ", entry.allPaths())))
                .toList());
    }

}
