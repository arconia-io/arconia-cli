package io.arconia.cli.command.template;

import java.nio.file.Path;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.project.ProjectBatchPushArguments;
import io.arconia.cli.project.ProjectPublisher;
import io.arconia.cli.project.ProjectPushArguments;
import io.arconia.cli.project.ProjectPushReport;
import io.arconia.cli.utils.IoUtils;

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

    @Option(name = "tag", defaultValue = "latest", description = "The version tag (e.g. 'latest', semantic version number, commit sha)")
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
        var projectPublisher = new ProjectPublisher(ArtifactRegistry.create(registryOptions), console);

        if (StringUtils.hasText(ref)) {
            projectPublisher.publish(ProjectPushArguments.builder()
                    .ref(ref)
                    .tag(tag)
                    .annotations(checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations)))
                    .projectPath(projectPath)
                    .reportFileName(reportFileName)
                    .build());
        }
        else {
            projectPublisher.publish(ProjectBatchPushArguments.builder()
                    .baseRef(baseRef)
                    .tag(tag)
                    .annotations(checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations)))
                    .projectPath(projectPath)
                    .reportFileName(reportFileName)
                    .build());
        }
    }

}
