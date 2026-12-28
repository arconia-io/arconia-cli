package io.arconia.cli.command.skills;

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
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        if (CollectionUtils.isEmpty(skillRefs) && CollectionUtils.isEmpty(skillNames)) {
            throw new CliUsageException("At least one of --ref or --name must be specified.");
        }
        List<String> additionalBasePaths = CollectionUtils.isEmpty(agents) ? List.of() : checkUsage(() -> AgentVendor.resolveBasePaths(agents));
        List<SkillRef> refs = new ArrayList<>();
        if (skillRefs != null) {
            for (String ref : skillRefs) {
                refs.add(checkUsage(() -> SkillRef.parse(ref)));
            }
        }

        SkillsProject project = SkillsProject.load(IoUtils.getProjectPath(path));
        Registry registry = ArtifactRegistry.create(registryOptions);

        if (skillNames != null) {
            var collectionService = new SkillCollectionService(registry, console);
            for (String skillName : skillNames) {
                SkillCollectionService.SkillMatch match = collectionService.findSkill(skillName, collectionAlias);
                String ref = match.skill().installRef();
                if (ref == null) {
                    throw new CliException("Skill '%s' in collection '%s' has no OCI reference.".formatted(skillName, match.collectionName()));
                }
                console.verbose("Skill '%s' found in collection '%s': %s".formatted(skillName, match.collectionName(), ref));
                refs.add(SkillRef.parse(ref));
            }
        }

        var installer = new SkillInstaller(registry, console);
        for (SkillRef ref : refs) {
            installer.install(project, ref, additionalBasePaths);
        }
    }

}
