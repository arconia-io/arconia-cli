package io.arconia.cli.command.template;

import java.io.IOException;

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
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.catalog.service.ProjectCatalogRegistry;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;

/**
 * Updates one or all the registered template catalogs.
 */
@CommandDefinition(
    name = "update",
    aliases = "upgrade",
    description = "Update a registered template catalog or all registered catalogs.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateCatalogUpdateCommand extends BaseCommand {

    @Option(name = "name", description = "The name of the template catalog to update. If not set, all registered catalogs are updated")
    @Nullable
    public String catalogName;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        try {
            var catalogService = new ProjectCatalogService(ArtifactRegistry.create(registryOptions), console);

            if (StringUtils.hasText(catalogName)) {
                catalogService.updateCatalog(catalogName);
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
                catalogService.updateCatalog(entry.name());
            }
        }
        catch (IOException ex) {
            throw new CliException("Failed to update catalog: %s".formatted(ex.getMessage()), ex);
        }
    }

}
