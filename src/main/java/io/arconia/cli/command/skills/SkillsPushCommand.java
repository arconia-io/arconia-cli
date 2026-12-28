package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.ArtifactPublishReport;
import io.arconia.cli.skills.SkillBatchPublisher;
import io.arconia.cli.skills.SkillBatchPublisher.BatchEntryResult;
import io.arconia.cli.skills.SkillFrontmatterParser;
import io.arconia.cli.skills.SkillPublisher;
import io.arconia.cli.skills.SkillRef;
import io.arconia.cli.utils.DateTimeUtils;
import io.arconia.cli.utils.IoUtils;

/**
 * Publishes one or more agent skills as OCI artifacts.
 */
@CommandDefinition(
    name = "push",
    description = "Push agent skill(s) as OCI artifact(s).",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsPushCommand extends BaseCommand {

    @Option(name = "ref", required = true, description = """
            The OCI artifact reference. For a single skill, the full reference (e.g. ghcr.io/org/skills/my-skill).
            With --all, the base reference (e.g. ghcr.io/org/skills)""")
    public String skillRef;

    @Option(name = "path", required = true, completeFallback = CompletionFallback.DIRECTORIES, description = """
            The path to the skill directory (must contain SKILL.md) or, with --all,
            the parent directory containing the skill directories""")
    public String skillPath;

    @Option(name = "tag", required = true, description = "The semver version tag (e.g. 1.0.0). Use --additional-tag for other tags like 'latest'")
    public String tag;

    @OptionList(name = "additional-tag", description = "Additional tag to apply to the same artifact (e.g. latest). Repeat the option or separate values with commas")
    @Nullable
    public List<String> additionalTags;

    @OptionList(name = "annotation", valueSeparator = OptionList.NO_SEPARATOR,
                description = "Additional annotation in key=value format (e.g. --annotation org.opencontainers.image.vendor=arconia). Repeat the option for more annotations")
    @Nullable
    public List<String> annotations;

    @Option(name = "all", hasValue = false, description = "Discover and push all skills found as direct subdirectories of --path")
    public boolean pushAll;

    @Option(name = "output-report", fallbackValue = ArtifactPublishReport.DEFAULT_SKILLS_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Write a publish report file. Uses '" + ArtifactPublishReport.DEFAULT_SKILLS_FILENAME + "' when given without a value (use --output-report=<path> for a custom path)")
    @Nullable
    public String outputReport;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        try {
            Path basePath = Path.of(skillPath).toAbsolutePath();
            Map<String, String> extraAnnotations = checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations));
            var batchPublisher = new SkillBatchPublisher(new SkillPublisher(ArtifactRegistry.create(registryOptions)));

            if (pushAll) {
                pushAllSkills(console, batchPublisher, basePath, extraAnnotations);
            }
            else {
                pushSingleSkill(console, batchPublisher, basePath, extraAnnotations);
            }
        }
        catch (IOException ex) {
            throw new CliException("Failed to publish skills: %s".formatted(ex.getMessage()), ex);
        }
        catch (IllegalArgumentException ex) {
            throw new CliException("Invalid input: %s".formatted(ex.getMessage()), ex);
        }
    }

    private void pushSingleSkill(CliConsole console, SkillBatchPublisher batchPublisher, Path skillDirectory,
            Map<String, String> extraAnnotations) throws IOException {
        console.info("Publishing skill '%s'...".formatted(skillDirectory.getFileName()));
        console.newLine();

        SkillPublisher.PublishResult result = batchPublisher.publishSingle(skillDirectory, skillRef, tag, additionalTags, extraAnnotations);
        SkillRef resolvedRef = result.ref();
        reportPublishedSkill(console, result, resolvedRef, resolvedRef.digest());

        if (outputReport != null) {
            saveReport(console, ArtifactPublishReport.empty(DateTimeUtils.nowIso())
                    .withArtifact(toReportEntry(result, resolvedRef, resolvedRef.digest())));
        }
    }

    private void pushAllSkills(CliConsole console, SkillBatchPublisher batchPublisher, Path parentPath,
            Map<String, String> extraAnnotations) throws IOException {
        List<Path> skillDirectories = IoUtils.discoverSubDirectoriesWithFile(parentPath, SkillFrontmatterParser.SKILL_FILENAME);
        if (skillDirectories.isEmpty()) {
            throw new CliException("No skill directories found under: %s".formatted(parentPath));
        }

        console.info("Discovered %d skill(s) under %s".formatted(skillDirectories.size(), parentPath));
        console.newLine();

        SkillBatchPublisher.BatchPublishResult batchResult = batchPublisher.publishAll(parentPath, skillRef, tag, additionalTags, extraAnnotations);

        ArtifactPublishReport report = ArtifactPublishReport.empty(DateTimeUtils.nowIso());
        for (BatchEntryResult entryResult : batchResult.results()) {
            switch (entryResult) {
                case BatchEntryResult.Success success -> {
                    SkillPublisher.PublishResult publishResult = success.publishResult();
                    String digest = publishResult.ref().digest();
                    reportPublishedSkill(console, publishResult, success.targetRef(), digest);
                    report = report.withArtifact(toReportEntry(publishResult, success.targetRef(), digest));
                }
                case BatchEntryResult.Failure failure ->
                    console.error("Failed to publish '%s': %s".formatted(failure.directoryName(), failure.errorMessage()));
            }
            console.newLine();
        }

        console.info("Published %d/%d skill(s)".formatted(batchResult.successCount(), batchResult.totalCount()));

        if (outputReport != null) {
            saveReport(console, report);
        }

        int failedCount = batchResult.totalCount() - batchResult.successCount();
        if (failedCount > 0) {
            throw new CliException("%d skill(s) could not be published.".formatted(failedCount));
        }
    }

    private void reportPublishedSkill(CliConsole console, SkillPublisher.PublishResult result, SkillRef targetRef, String digest) {
        console.info("Published skill '%s'".formatted(result.config().name()));
        console.info("OCI Artifact: %s".formatted(targetRef.fullTagReference()));
        if (additionalTags != null) {
            for (String additionalTag : additionalTags) {
                console.info("Tagged: %s:%s".formatted(targetRef.repository(), additionalTag));
            }
        }
        console.info("Digest: %s".formatted(digest));
    }

    private ArtifactPublishReport.ArtifactEntry toReportEntry(SkillPublisher.PublishResult result, SkillRef targetRef, String digest) {
        return new ArtifactPublishReport.ArtifactEntry(result.config().name(), targetRef.fullTagReference(), tag, digest,
                result.config().description());
    }

    private void saveReport(CliConsole console, ArtifactPublishReport report) throws IOException {
        Path reportPath = Path.of(outputReport).toAbsolutePath();
        report.save(reportPath);
        console.newLine();
        console.info("Report: %s".formatted(reportPath));
    }

}
