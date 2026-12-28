package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Mixin;
import org.aesh.command.option.Option;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.command.options.RegistryOptions;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillInstaller;
import io.arconia.cli.skills.SkillsManifest;
import io.arconia.cli.utils.IoUtils;

/**
 * Installs all the agent skills declared in the skills manifest of a project.
 */
@CommandDefinition(
    name = "install",
    description = "Install all agent skills declared in skills.json.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class SkillsInstallCommand extends BaseCommand {

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The project root directory. Defaults to the current working directory")
    @Nullable
    public String path;

    @Mixin
    public RegistryOptions registryOptions;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        Path projectRoot = IoUtils.getProjectPath(path);

        SkillsManifest manifest;
        try {
            manifest = SkillsManifest.load(projectRoot);
        }
        catch (IOException ex) {
            throw new CliException("Failed to read %s: %s".formatted(SkillsManifest.FILENAME, ex.getMessage()), ex);
        }

        if (manifest.skills().isEmpty()) {
            console.info("No skills declared in %s.".formatted(SkillsManifest.FILENAME));
            return;
        }

        console.info("Installing %d skill(s) from %s...".formatted(manifest.skills().size(), SkillsManifest.FILENAME));

        var installer = new SkillInstaller(ArtifactRegistry.create(registryOptions));
        for (SkillsManifest.SkillEntry entry : manifest.skills()) {
            String reference = entry.version() != null ? "%s:%s".formatted(entry.source(), entry.version()) : entry.source();
            List<String> additionalBasePaths = entry.additionalBasePaths() != null ? entry.additionalBasePaths() : List.of();
            SkillInstallation.installByRef(reference, installer, projectRoot, additionalBasePaths, console);
        }
    }

}
