package io.arconia.cli.command.template;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.project.catalog.service.ProjectCatalogRegistry;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;

/**
 * Lists the project templates available in the registered catalogs.
 */
@CommandDefinition(
    name = "list",
    aliases = "ls",
    description = "List available project templates from the registered catalogs.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateListCommand extends BaseCommand {

    @Option(name = "name", description = "The name of the registered catalog to list the project templates for. If not set, all registered catalogs are listed")
    @Nullable
    public String catalogName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) throws Exception {
        var catalogService = new ProjectCatalogService(ArtifactRegistry.create(registryOptions), console);

        if (StringUtils.hasText(catalogName)) {
            catalogService.listCatalog(catalogName);
            return;
        }

        catalogService.ensureBuiltInCatalogRegistered();
        var registry = ProjectCatalogRegistry.load();
        if (registry.catalogs().isEmpty()) {
            console.info("No template catalogs registered. Run 'arconia template catalog add' to register one.");
            return;
        }
        for (var entry : registry.catalogs()) {
            console.newLine();
            catalogService.listCatalog(entry.name());
        }
    }

}
