package io.arconia.cli.command.template;

import java.io.IOException;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;

/**
 * Removes a template catalog from the CLI configuration.
 */
@CommandDefinition(
    name = "remove",
    aliases = "rm",
    description = "Remove a template catalog from the Arconia CLI configuration.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateCatalogRemoveCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "The name of the catalog to remove")
    public String catalogName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        try {
            var catalogService = new ProjectCatalogService(ArtifactRegistry.create(registryOptions), console);
            catalogService.removeCatalog(catalogName);
        }
        catch (IOException ex) {
            throw new CliException("Failed to remove catalog: %s".formatted(ex.getMessage()), ex);
        }
    }

}
