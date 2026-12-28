package io.arconia.cli.command.template;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;
import io.arconia.cli.utils.IoUtils;

/**
 * Registers a template catalog with the CLI configuration.
 */
@CommandDefinition(
    name = "add",
    description = "Register a template catalog with the Arconia CLI configuration.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateCatalogAddCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "The name of the template catalog (e.g. arconia-project-templates)")
    public String catalogName;

    @Option(name = "ref", required = true, description = "The OCI artifact reference for the catalog (e.g. ghcr.io/arconia-io/arconia-templates/catalog)")
    public String catalogRef;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        checkUsage(() -> IoUtils.requireSimpleName(catalogName, "catalog name"));
        new ProjectCatalogService(ArtifactRegistry.create(registryOptions), console).addCatalog(catalogName, catalogRef);
    }

}
