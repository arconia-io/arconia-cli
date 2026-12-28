package io.arconia.cli.command.skills;

import java.nio.file.Path;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.utils.OciUtils;
import io.arconia.cli.skills.SkillCollectionPushArguments;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.skills.ArtifactPublishReport;
import io.arconia.cli.skills.SkillCollectionPublisher;
import io.arconia.cli.utils.SemverUtils;

/**
 * Publishes a collection of agent skills as an OCI Index.
 */
@CommandDefinition(
    name = "push",
    description = "Build and push a skills collection as an OCI Index.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsCollectionPushCommand extends BaseCommand {

    @Option(name = "ref", required = true, description = "The OCI artifact reference for the collection (e.g. ghcr.io/org/skills-collection)")
    public String collectionRef;

    @Option(name = "name", required = true, description = "The collection identifier (e.g. arconia-io)")
    public String collectionName;

    @Option(name = "tag", required = true, description = "The semver version tag for the collection (e.g. 1.0.0). Use --additional-tag for other tags like 'latest'")
    public String tag;

    @OptionList(name = "additional-tag", description = "Additional tag to apply to the collection (e.g. latest). Repeat the option or separate values with commas")
    @Nullable
    public List<String> additionalTags;

    @Option(name = "from-report", fallbackValue = ArtifactPublishReport.DEFAULT_SKILLS_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Include the skills listed in a publish report file (from 'arconia skills push --output-report'). Uses '"
                    + ArtifactPublishReport.DEFAULT_SKILLS_FILENAME + "' when given without a value (use --from-report=<path> for a custom path)")
    @Nullable
    public String fromReport;

    @OptionList(name = "skill", description = "OCI reference of a skill to include (e.g. ghcr.io/org/skills/pull-request:1.0.0), in addition to the ones of --from-report. Repeat the option or separate values with commas")
    @Nullable
    public List<String> skillRefs;

    @Option(name = "description", description = "A short description of the collection")
    @Nullable
    public String collectionDescription;

    @OptionList(name = "annotation", valueSeparator = OptionList.NO_SEPARATOR,
                description = "Additional annotation in key=value format (e.g. --annotation org.opencontainers.image.vendor=arconia). Repeat the option for more annotations")
    @Nullable
    public List<String> annotations;

    @Option(name = "output-report", fallbackValue = ArtifactPublishReport.DEFAULT_COLLECTION_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Write a publish report file. Uses '" + ArtifactPublishReport.DEFAULT_COLLECTION_FILENAME + "' when given without a value (use --output-report=<path> for a custom path)")
    @Nullable
    public String outputReport;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        if (!StringUtils.hasText(fromReport) && CollectionUtils.isEmpty(skillRefs)) {
            throw new CliUsageException("At least one of --from-report or --skill must be specified.");
        }
        if (!SemverUtils.isSemver(tag)) {
            throw new CliUsageException("Tag '%s' is not a valid semver version (e.g. 1.0.0). Use --additional-tag for other tags like 'latest'.".formatted(tag));
        }

        var publisher = new SkillCollectionPublisher(ArtifactRegistry.create(registryOptions), console);
        publisher.publish(new SkillCollectionPushArguments(
                checkUsage(() -> OciUtils.publishTarget(collectionRef, tag)),
                collectionName,
                collectionDescription,
                additionalTags,
                checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations)),
                StringUtils.hasText(fromReport) ? Path.of(fromReport).toAbsolutePath() : null,
                skillRefs,
                StringUtils.hasText(outputReport) ? Path.of(outputReport).toAbsolutePath() : null));
    }

}
