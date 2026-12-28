package io.arconia.cli.command.template;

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
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.project.ProjectPublisher;
import io.arconia.cli.project.ProjectPushReport;
import io.arconia.cli.utils.IoUtils;
import io.arconia.cli.utils.OciUtils;

/**
 * Publishes one or more project templates as OCI artifacts.
 */
@CommandDefinition(
    name = "push",
    description = "Publish a project template as an OCI artifact.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplatePushCommand extends BaseCommand {

    @Option(name = "ref", exclusiveWith = "base-ref",
            description = "The full OCI artifact reference for a single project template (e.g. ghcr.io/arconia-io/arconia-templates/server-http)")
    @Nullable
    public String ref;

    @Option(name = "base-ref", exclusiveWith = "ref", description = """
            The base OCI reference for all discovered project templates (e.g. ghcr.io/arconia-io/arconia-templates).
            Discovers and pushes all templates found as direct subdirectories of --path""")
    @Nullable
    public String baseRef;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES, description = """
            Path to the template directory or, with --base-ref, the parent directory to discover templates in.
            Defaults to the current working directory""")
    @Nullable
    public String path;

    @Option(name = "tag", description = "The version tag (e.g. a semantic version number or a commit sha). Defaults to the tag of --ref or, without one, to 'latest'")
    @Nullable
    public String tag;

    @OptionList(name = "annotation", valueSeparator = OptionList.NO_SEPARATOR,
                description = "Additional annotation in key=value format (e.g. --annotation org.opencontainers.image.vendor=arconia). Repeat the option for more annotations")
    @Nullable
    public List<String> annotations;

    @Option(name = "output-report", fallbackValue = ProjectPushReport.DEFAULT_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Write a publish report file. Uses '" + ProjectPushReport.DEFAULT_FILENAME + "' when given without a value (use --output-report=<path> for a custom path)")
    @Nullable
    public String reportFileName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        if (!StringUtils.hasText(ref) && !StringUtils.hasText(baseRef)) {
            throw new CliUsageException("One of --ref or --base-ref must be specified.");
        }

        Path projectPath = IoUtils.getProjectPath(path);
        Map<String, String> additionalAnnotations = checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations));
        Path reportPath = StringUtils.hasText(reportFileName) ? Path.of(reportFileName).toAbsolutePath() : null;
        var projectPublisher = new ProjectPublisher(ArtifactRegistry.create(registryOptions), console);

        if (StringUtils.hasText(ref)) {
            ContainerRef target = checkUsage(() -> OciUtils.publishTarget(ref, tag));
            projectPublisher.publish(projectPath, target, additionalAnnotations, reportPath);
        }
        else {
            checkUsage(() -> OciUtils.requireRepository(baseRef, "--base-ref"));
            projectPublisher.publishAll(projectPath, baseRef, StringUtils.hasText(tag) ? tag : OciUtils.DEFAULT_TAG, additionalAnnotations, reportPath);
        }
    }

}
