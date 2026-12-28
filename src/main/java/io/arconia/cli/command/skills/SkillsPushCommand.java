package io.arconia.cli.command.skills;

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
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.utils.OciUtils;
import io.arconia.cli.utils.SemverUtils;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.skills.ArtifactPublishReport;
import io.arconia.cli.skills.SkillPublisher;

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
            It must end with the skill name.
            With --all, the base reference (e.g. ghcr.io/org/skills): each skill is pushed to <ref>/<skill name>""")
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
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        if (!SemverUtils.isSemver(tag)) {
            throw new CliUsageException("Tag '%s' is not a valid semver version (e.g. 1.0.0). Use --additional-tag for other tags like 'latest'.".formatted(tag));
        }
        Path basePath = Path.of(skillPath).toAbsolutePath().normalize();
        Map<String, String> extraAnnotations = checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations));
        List<String> tags = additionalTags != null ? additionalTags : List.of();
        Path reportPath = StringUtils.hasText(outputReport) ? Path.of(outputReport).toAbsolutePath() : null;
        var publisher = new SkillPublisher(ArtifactRegistry.create(registryOptions), console);

        if (pushAll) {
            checkUsage(() -> OciUtils.requireRepository(skillRef, "--ref"));
            publisher.publishAll(basePath, skillRef, tag, tags, extraAnnotations, reportPath);
        }
        else {
            ContainerRef target = checkUsage(() -> OciUtils.publishTarget(skillRef, tag));
            publisher.publish(basePath, target, tags, extraAnnotations, reportPath);
        }
    }

}
