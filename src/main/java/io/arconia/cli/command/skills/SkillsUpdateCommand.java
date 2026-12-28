package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import land.oras.Registry;
import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;
import org.springframework.util.CollectionUtils;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillInstaller;
import io.arconia.cli.skills.SkillUpdater;
import io.arconia.cli.skills.SkillUpdater.UpdateCheckResult;
import io.arconia.cli.skills.SkillsLockfile;
import io.arconia.cli.skills.SkillsManifest;
import io.arconia.cli.utils.IoUtils;

/**
 * Updates the agent skills installed in a project to their newest versions.
 */
@CommandDefinition(
    name = "update",
    aliases = "upgrade",
    description = "Update agent skills in the project.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsUpdateCommand extends BaseCommand {

    @OptionList(name = "name", exclusiveWith = "all",
                description = "The name of the agent skill to update. Repeat the option or separate values with commas. If not set, all skills are updated")
    @Nullable
    public List<String> skillNames;

    @Option(name = "all", hasValue = false, exclusiveWith = "name", description = "Update all agent skills in the project")
    public boolean updateAll;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        Path projectRoot = IoUtils.getProjectPath(path);

        console.info("Checking for skill updates...");

        SkillsLockfile lockfile;
        SkillsManifest manifest;
        try {
            lockfile = SkillsLockfile.load(projectRoot);
            manifest = SkillsManifest.load(projectRoot);
        }
        catch (IOException ex) {
            throw new CliException("Failed to update skills: %s".formatted(ex.getMessage()), ex);
        }

        if (lockfile.skills().isEmpty()) {
            console.info("No skills installed. Nothing to update.");
            return;
        }

        List<SkillsLockfile.LockfileEntry> toUpdate = lockfile.skills();
        if (!updateAll && !CollectionUtils.isEmpty(skillNames)) {
            toUpdate = lockfile.skills().stream().filter(entry -> skillNames.contains(entry.name())).toList();
            if (toUpdate.isEmpty()) {
                throw new CliException("None of the specified skills are installed.");
            }
        }

        Registry registry = ArtifactRegistry.create(registryOptions);
        var updater = new SkillUpdater(registry, new SkillInstaller(registry));

        int updatedCount = 0;
        int failedCount = 0;
        for (SkillsLockfile.LockfileEntry entry : toUpdate) {
            try {
                console.verbose("Available tags for %s: %s".formatted(entry.name(), updater.listTags(entry)));

                // The manifest is the source of truth for the additional base paths.
                SkillsManifest.SkillEntry manifestEntry = manifest.findSkill(entry.name());
                List<String> additionalBasePaths = manifestEntry != null && manifestEntry.additionalBasePaths() != null
                        ? manifestEntry.additionalBasePaths()
                        : List.of();

                switch (updater.checkForUpdate(entry)) {
                    case UpdateCheckResult.UpToDate upToDate ->
                        console.info("  %s (%s) is up to date.".formatted(upToDate.name(), upToDate.tag()));
                    case UpdateCheckResult.UpdateAvailable updateAvailable -> {
                        console.info("  Updating %s from %s to %s...".formatted(
                                updateAvailable.name(), updateAvailable.currentTag(), updateAvailable.newestTag()));
                        SkillInstaller.InstallResult result = updater.applyUpdate(updateAvailable.newestRef(), projectRoot, additionalBasePaths);
                        updatedCount++;
                        console.info("  Updated %s to %s.".formatted(updateAvailable.name(), updateAvailable.newestTag()));
                        console.verbose("Digest: %s".formatted(result.ref().digest()));
                    }
                }
            }
            catch (Exception ex) {
                failedCount++;
                console.error("Failed to update %s: %s".formatted(entry.name(), ex.getMessage()));
            }
        }

        console.info(updatedCount == 0 ? "No skills were updated." : "Updated %d skill(s).".formatted(updatedCount));
        if (failedCount > 0) {
            throw new CliException("%d skill(s) could not be updated.".formatted(failedCount));
        }
    }

}
