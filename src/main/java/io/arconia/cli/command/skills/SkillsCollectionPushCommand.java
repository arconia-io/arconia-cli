package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import land.oras.ContainerRef;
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
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.skills.ArtifactPublishReport;
import io.arconia.cli.skills.SkillCollectionPublisher;
import io.arconia.cli.utils.DateTimeUtils;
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

    @OptionList(name = "skill", description = "OCI reference of a skill to include (e.g. ghcr.io/org/skills/pull-request:1.0.0). Repeat the option or separate values with commas")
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
    protected void run(CliConsole console, CommandInvocation invocation) {
        boolean hasReport = StringUtils.hasText(fromReport);
        if (!hasReport && CollectionUtils.isEmpty(skillRefs)) {
            throw new CliUsageException("At least one of --from-report or --skill must be specified.");
        }
        if (!SemverUtils.isSemver(tag)) {
            throw new CliUsageException("Tag '%s' is not a valid semver version (e.g. 1.0.0). Use --additional-tag for other tags like 'latest'.".formatted(tag));
        }

        console.info("Publishing skills collection...");
        console.newLine();

        try {
            Map<String, String> extraAnnotations = new LinkedHashMap<>(checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations)));
            if (StringUtils.hasText(collectionDescription)) {
                extraAnnotations.put(ArtifactAnnotations.OCI_DESCRIPTION, collectionDescription);
            }

            var publisher = new SkillCollectionPublisher(ArtifactRegistry.create(registryOptions));
            String fullRef = "%s:%s".formatted(collectionRef, tag);
            ContainerRef containerRef = ContainerRef.parse(fullRef);

            SkillCollectionPublisher.PublishResult result;
            if (hasReport) {
                Path reportPath = Path.of(fromReport).toAbsolutePath();
                console.verbose("Loading publish report from: %s".formatted(reportPath));
                ArtifactPublishReport report = ArtifactPublishReport.load(reportPath);
                console.info("Loaded publish report with %d artifact(s).".formatted(report.artifacts().size()));
                result = publisher.publishFromReport(report, containerRef, collectionName, tag, extraAnnotations);
            }
            else {
                console.info("Resolving %d skill reference(s) from registry...".formatted(skillRefs.size()));
                result = publisher.publishFromRefs(skillRefs, containerRef, collectionName, tag, extraAnnotations);
            }

            console.newLine();
            console.info("Published collection '%s'".formatted(collectionName));
            console.info("OCI Artifact: %s".formatted(fullRef));
            console.info("Skills: %d".formatted(result.skillCount()));
            if (additionalTags != null) {
                for (String additionalTag : additionalTags) {
                    publisher.tag(result, collectionRef, additionalTag);
                    console.info("Tagged: %s:%s".formatted(collectionRef, additionalTag));
                }
            }
            console.info("Digest: %s".formatted(result.digest()));

            if (outputReport != null) {
                ArtifactPublishReport publishReport = ArtifactPublishReport.empty(DateTimeUtils.nowIso())
                        .withArtifact(new ArtifactPublishReport.ArtifactEntry(collectionName, fullRef, tag, result.digest(), collectionDescription));
                Path reportPath = Path.of(outputReport).toAbsolutePath();
                publishReport.save(reportPath);
                console.newLine();
                console.info("Report: %s".formatted(reportPath));
            }
        }
        catch (IOException ex) {
            throw new CliException("Failed to publish collection: %s".formatted(ex.getMessage()), ex);
        }
        catch (IllegalArgumentException ex) {
            throw new CliException("Invalid input: %s".formatted(ex.getMessage()), ex);
        }
    }

}
