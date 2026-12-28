package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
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
    protected void run(CliConsole console, CommandInvocation invocation) throws InterruptedException {
        Path projectRoot = IoUtils.getProjectPath(path);
        int pathsLeftInPlace = 0;

        try {
            SkillsManifest manifest = SkillsManifest.load(projectRoot);
            SkillsLockfile lockfile = SkillsLockfile.load(projectRoot);

            for (String skillName : skillNames) {
                SkillsLockfile.LockfileEntry lockEntry = lockfile.findEntry(skillName);

                if (lockEntry == null) {
                    console.verbose("Skill '%s' not found in %s, skipping.".formatted(skillName, SkillsLockfile.FILENAME));
                }
                else if (!skipConfirmation && !confirmRemoval(invocation, projectRoot, lockEntry)) {
                    console.info("Skipped '%s'.".formatted(skillName));
                    continue;
                }
                else {
                    pathsLeftInPlace += deleteFiles(console, projectRoot, lockEntry);
                    lockfile = lockfile.removeEntry(skillName);
                    console.info("Removed skill '%s'.".formatted(skillName));
                }

                // Always remove it from the manifest, even if it was not installed.
                if (manifest.findSkill(skillName) != null) {
                    manifest = manifest.removeSkill(skillName);
                }
            }

            manifest.save(projectRoot);
            lockfile.save(projectRoot);
        }
        catch (IOException ex) {
            throw new CliException("Failed to remove skill: %s".formatted(ex.getMessage()), ex);
        }

        if (pathsLeftInPlace > 0) {
            throw new CliException("%d path(s) were left in place because they do not look like installed skills."
                    .formatted(pathsLeftInPlace));
        }
    }

    private boolean confirmRemoval(CommandInvocation invocation, Path projectRoot, SkillsLockfile.LockfileEntry lockEntry)
            throws InterruptedException {
        List<String> existingPaths = allPaths(lockEntry).stream()
                .filter(relativePath -> Files.exists(projectRoot.resolve(relativePath), LinkOption.NOFOLLOW_LINKS))
                .toList();
        if (existingPaths.isEmpty()) {
            return true;
        }
        return confirm(invocation, "Remove skill '%s' and delete %s?".formatted(lockEntry.name(), String.join(", ", existingPaths)));
    }

    /**
     * Deletes the files of an installed skill.
     *
     * @return the number of paths recorded in the lock file that were left in place
     *         because they do not look like something the installer created
     */
    private static int deleteFiles(CliConsole console, Path projectRoot, SkillsLockfile.LockfileEntry lockEntry) throws IOException {
        int pathsLeftInPlace = 0;
        Path normalizedRoot = projectRoot.toAbsolutePath().normalize();

        Path primaryDirectory = projectRoot.resolve(lockEntry.path());
        if (Files.exists(primaryDirectory)) {
            try {
                IoUtils.deleteSkillDirectory(primaryDirectory, projectRoot, SkillInstaller.DEFAULT_SKILLS_PATH);
                console.verbose("Deleted directory: %s".formatted(primaryDirectory));
            }
            catch (IllegalArgumentException ex) {
                console.error(ex.getMessage());
                pathsLeftInPlace++;
            }
        }

        if (lockEntry.additionalPaths() == null) {
            return pathsLeftInPlace;
        }
        for (String additionalPath : lockEntry.additionalPaths()) {
            Path additionalEntry = normalizedRoot.resolve(additionalPath).normalize();
            if (!additionalEntry.startsWith(normalizedRoot) || additionalEntry.equals(normalizedRoot)) {
                console.error("Refusing to delete '%s': it is not inside the project.".formatted(additionalPath));
                pathsLeftInPlace++;
                continue;
            }
            try {
                IoUtils.deleteSkillLink(additionalEntry, lockEntry.name());
                console.verbose("Deleted: %s".formatted(additionalEntry));
            }
            catch (IllegalArgumentException ex) {
                console.error(ex.getMessage());
                pathsLeftInPlace++;
            }
        }
        return pathsLeftInPlace;
    }

    private static List<String> allPaths(SkillsLockfile.LockfileEntry lockEntry) {
        List<String> paths = new ArrayList<>();
        paths.add(lockEntry.path());
        if (lockEntry.additionalPaths() != null) {
            paths.addAll(lockEntry.additionalPaths());
        }
        return paths;
    }

}
