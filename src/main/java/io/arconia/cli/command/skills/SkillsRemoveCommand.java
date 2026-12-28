package io.arconia.cli.command.skills;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.skills.SkillsProject;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillInstaller;
import io.arconia.cli.skills.SkillsLockfile;
import io.arconia.cli.skills.SkillsManifest;
import io.arconia.cli.utils.IoUtils;

/**
 * Removes agent skills from a project.
 */
@CommandDefinition(
    name = "remove",
    aliases = "rm",
    description = "Remove agent skills from the project.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsRemoveCommand extends BaseCommand {

    @OptionList(name = "name", required = true, description = "The name of the agent skill to remove. Repeat the option or separate values with commas")
    public List<String> skillNames;

    @Option(shortName = 'y', name = "yes", hasValue = false, description = "Do not ask for confirmation before deleting files")
    public boolean skipConfirmation;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        SkillsProject project = SkillsProject.load(IoUtils.getProjectPath(path));

        List<String> notInstalled = new ArrayList<>();
        List<String> leftInPlace = new ArrayList<>();
        for (String skillName : skillNames) {
            SkillsLockfile.LockfileEntry installed = project.lockfile().find(skillName);
            if (installed == null && project.manifest().find(skillName) == null) {
                notInstalled.add(skillName);
            }
            else if (installed == null) {
                // Declared but never installed: there are no files to delete.
                project.remove(skillName);
                project.save();
                console.info("Removed skill '%s' from %s.".formatted(skillName, SkillsManifest.FILENAME));
            }
            else if (!skipConfirmation && !confirmRemoval(invocation, project, installed)) {
                console.info("Skipped '%s'.".formatted(skillName));
            }
            else {
                leftInPlace.addAll(SkillInstaller.uninstall(project, installed, console));
                console.info("Removed skill '%s'.".formatted(skillName));
            }
        }

        if (!leftInPlace.isEmpty()) {
            throw new CliException("%d path(s) were left in place because they do not look like installed skills."
                    .formatted(leftInPlace.size()));
        }
        if (!notInstalled.isEmpty()) {
            throw new CliException("Not installed: %s. Run 'arconia skills list' to see the installed skills.".formatted(String.join(", ", notInstalled)));
        }
    }

    private boolean confirmRemoval(CommandInvocation invocation, SkillsProject project, SkillsLockfile.LockfileEntry installed)
            throws InterruptedException {
        List<String> existingPaths = installed.allPaths().stream()
                .filter(relativePath -> Files.exists(project.root().resolve(relativePath), LinkOption.NOFOLLOW_LINKS))
                .toList();
        if (existingPaths.isEmpty()) {
            return true;
        }
        return confirm(invocation, "Remove skill '%s' and delete %s?".formatted(installed.name(), String.join(", ", existingPaths)));
    }

}
