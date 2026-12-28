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
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.skills.AgentVendor;
import io.arconia.cli.skills.SkillCollectionService;
import io.arconia.cli.skills.SkillInstaller;
import io.arconia.cli.utils.IoUtils;

/**
 * Adds agent skills to a project, by OCI reference or by name from a registered collection.
 */
@CommandDefinition(
    name = "add",
    description = "Add agent skills to the project. Use --ref for direct OCI references, or --name to look up skills from a registered collection.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsAddCommand extends BaseCommand {

    @OptionList(name = "ref", description = "The OCI artifact reference for the agent skill (e.g. ghcr.io/org/repo/skill:1.0.0). Repeat the option or separate values with commas")
    @Nullable
    public List<String> skillRefs;

    @OptionList(name = "name", description = "The skill name to look up from a registered collection. Repeat the option or separate values with commas")
    @Nullable
    public List<String> skillNames;

    @OptionList(name = "agent", description = "Additional agent vendor to also install the skill for (e.g. claude, vibe, continue, bob). Repeat the option or separate values with commas")
    @Nullable
    public List<String> agents;

    @Option(name = "collection", description = "The registered collection alias to search. If not set, all registered collections are searched")
    @Nullable
    public String collectionAlias;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        if (CollectionUtils.isEmpty(skillRefs) && CollectionUtils.isEmpty(skillNames)) {
            throw new CliUsageException("At least one of --ref or --name must be specified.");
        }

        List<String> additionalBasePaths = resolveAgentBasePaths();
        Path projectRoot = IoUtils.getProjectPath(path);
        Registry registry = ArtifactRegistry.create(registryOptions);
        var installer = new SkillInstaller(registry);

        if (!CollectionUtils.isEmpty(skillRefs)) {
            for (String ref : skillRefs) {
                SkillInstallation.installByRef(ref, installer, projectRoot, additionalBasePaths, console);
            }
        }

        if (!CollectionUtils.isEmpty(skillNames)) {
            var collectionService = new SkillCollectionService(registry);
            for (String name : skillNames) {
                installFromCollection(name, collectionService, installer, projectRoot, additionalBasePaths, console);
            }
        }
    }

    private List<String> resolveAgentBasePaths() {
        if (CollectionUtils.isEmpty(agents)) {
            return List.of();
        }
        try {
            return AgentVendor.resolveBasePaths(agents);
        }
        catch (IllegalArgumentException ex) {
            throw new CliUsageException(ex.getMessage());
        }
    }

    private void installFromCollection(String skillName, SkillCollectionService collectionService, SkillInstaller installer,
            Path projectRoot, List<String> additionalBasePaths, CliConsole console) {
        try {
            SkillCollectionService.CollectionSkillMatch match = collectionService.resolveSkillFromCollection(skillName, collectionAlias);
            String ref = match.skill().ref();
            if (ref == null || ref.isBlank()) {
                throw new CliException("Skill '%s' in collection '%s' has no OCI reference.".formatted(skillName, match.collectionName()));
            }

            console.verbose("Resolved skill '%s' from collection '%s': %s".formatted(skillName, match.collectionName(), ref));
            SkillInstallation.installByRef(ref, installer, projectRoot, additionalBasePaths, console);
        }
        catch (IOException ex) {
            throw new CliException("Failed to resolve skill '%s' from collection: %s".formatted(skillName, ex.getMessage()), ex);
        }
        catch (IllegalArgumentException ex) {
            throw new CliException(ex.getMessage());
        }
    }

}
