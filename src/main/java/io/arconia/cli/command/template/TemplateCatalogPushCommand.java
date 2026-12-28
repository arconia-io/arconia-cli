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
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliUsageException;
import io.arconia.cli.project.ProjectPushReport;
import io.arconia.cli.project.catalog.ProjectCatalogPublisher;
import io.arconia.cli.project.catalog.ProjectCatalogPushArguments;
import io.arconia.cli.project.catalog.ProjectCatalogPushReport;
import io.arconia.cli.utils.OciUtils;

/**
 * Publishes a catalog of project templates as an OCI artifact.
 */
@CommandDefinition(
    name = "push",
    description = "Publish a template catalog as an OCI artifact.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateCatalogPushCommand extends BaseCommand {

    @Option(name = "ref", required = true, description = "The full OCI artifact reference for the template catalog (e.g. ghcr.io/arconia-io/arconia-templates/catalog)")
    public String ref;

    @Option(name = "name", required = true, description = "The name of the catalog (e.g. arconia-templates)")
    public String name;

    @Option(name = "description", defaultValue = "A catalog of Java project templates published as OCI Artifacts and managed by the Arconia CLI.",
            description = "A short description of the catalog")
    public String description;

    @Option(name = "tag", description = "The version tag (e.g. a semantic version number or a commit sha). Defaults to the tag of --ref or, without one, to 'latest'")
    @Nullable
    public String tag;

    @Option(name = "from-report", fallbackValue = ProjectPushReport.DEFAULT_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Include the templates listed in a push report file (from 'arconia template push --output-report'). Uses '"
                    + ProjectPushReport.DEFAULT_FILENAME + "' when given without a value (use --from-report=<path> for a custom path)")
    @Nullable
    public String fromReport;

    @OptionList(name = "template", description = "OCI reference of a template to include (e.g. ghcr.io/arconia-io/arconia-templates/data), in addition to the ones of --from-report. Repeat the option or separate values with commas")
    @Nullable
    public List<String> projectRefs;

    @OptionList(name = "annotation", valueSeparator = OptionList.NO_SEPARATOR,
                description = "Additional annotation in key=value format (e.g. --annotation org.opencontainers.image.vendor=arconia). Repeat the option for more annotations")
    @Nullable
    public List<String> annotations;

    @Option(name = "output-report", fallbackValue = ProjectCatalogPushReport.DEFAULT_FILENAME, completeFallback = CompletionFallback.FILES,
            description = "Write a push report file. Uses '" + ProjectCatalogPushReport.DEFAULT_FILENAME + "' when given without a value (use --output-report=<path> for a custom path)")
    @Nullable
    public String reportFileName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        if (!StringUtils.hasText(fromReport) && CollectionUtils.isEmpty(projectRefs)) {
            throw new CliUsageException("At least one of --from-report or --template must be specified.");
        }

        var publisher = new ProjectCatalogPublisher(ArtifactRegistry.create(registryOptions), console);
        publisher.publish(new ProjectCatalogPushArguments(
                checkUsage(() -> OciUtils.publishTarget(ref, tag)),
                name,
                description,
                checkUsage(() -> ArtifactAnnotations.parseAnnotations(annotations)),
                StringUtils.hasText(fromReport) ? Path.of(fromReport).toAbsolutePath() : null,
                projectRefs,
                StringUtils.hasText(reportFileName) ? Path.of(reportFileName).toAbsolutePath() : null));
    }

}
