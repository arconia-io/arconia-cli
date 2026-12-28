package io.arconia.cli.command.skills;

import java.io.IOException;
import java.util.ArrayList;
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
import io.arconia.cli.skills.SkillsProject;
import io.arconia.cli.skills.SkillRef;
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

    @OptionList(name = "name",
                description = "The name of the agent skill to update. Repeat the option or separate values with commas. If not set, all skills are updated")
    @Nullable
    public List<String> skillNames;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        SkillsProject project = SkillsProject.load(IoUtils.getProjectPath(path));
        List<SkillsLockfile.LockfileEntry> toUpdate = project.lockfile().skills();
        if (toUpdate.isEmpty()) {
            console.info("No skills installed. Nothing to update.");
            return;
        }
        if (!CollectionUtils.isEmpty(skillNames)) {
            List<String> unknown = skillNames.stream().filter(name -> project.lockfile().find(name) == null).toList();
            if (!unknown.isEmpty()) {
                throw new CliException("Not installed: %s. Run 'arconia skills list' to see the installed skills.".formatted(String.join(", ", unknown)));
            }
            toUpdate = toUpdate.stream().filter(entry -> skillNames.contains(entry.name())).toList();
        }

        Registry registry = ArtifactRegistry.create(registryOptions);
        var updater = new SkillUpdater(registry);
        var installer = new SkillInstaller(registry, console);

        int updated = 0;
        List<String> failed = new ArrayList<>();
        for (SkillsLockfile.LockfileEntry entry : toUpdate) {
            try {
                switch (updater.checkForUpdate(entry)) {
                    case UpdateCheckResult.UpToDate upToDate ->
                        console.info("Skill '%s' (%s) is up to date.".formatted(upToDate.name(), upToDate.tag()));
                    case UpdateCheckResult.UpdateAvailable update -> {
                        SkillsManifest.SkillEntry declared = project.manifest().find(entry.name());
                        installer.install(project, SkillRef.parse(update.newestRef()),
                                declared != null && declared.additionalBasePaths() != null ? declared.additionalBasePaths() : List.of());
                        console.info(update.newestTag().equals(update.currentTag())
                                ? "Skill '%s' (%s) refreshed.".formatted(update.name(), update.currentTag())
                                : "Skill '%s' updated from %s to %s.".formatted(update.name(), update.currentTag(), update.newestTag()));
                        updated++;
                    }
                }
            }
            catch (IOException | RuntimeException ex) {
                console.warn("Cannot update skill '%s': %s".formatted(entry.name(), ex.getMessage()));
                failed.add(entry.name());
            }
        }

        console.info(updated == 0 ? "No skills were updated." : "Updated %d skill(s).".formatted(updated));
        if (!failed.isEmpty()) {
            throw new CliException("Could not update %d of %d skills: %s".formatted(failed.size(), toUpdate.size(), String.join(", ", failed)));
        }
    }

}
