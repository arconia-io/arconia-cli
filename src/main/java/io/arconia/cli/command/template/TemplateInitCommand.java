package io.arconia.cli.command.template;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.aesh.command.CommandDefinition;
import org.aesh.command.invocation.CommandInvocation;
import org.aesh.command.option.CompletionFallback;
import org.aesh.command.option.Option;
import org.aesh.command.option.OptionList;
import org.jspecify.annotations.Nullable;

import io.arconia.cli.command.BaseCommand;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.oci.ProjectConfig;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.project.oci.ProjectConfigWriter;
import io.arconia.cli.utils.IoUtils;

/**
 * Initializes the configuration file that prepares a project for publishing as a template.
 */
@CommandDefinition(
    name = "init",
    description = "Initialize a project.yml configuration file to prepare a project for publishing as a template.",
    completeFallback = CompletionFallback.NONE,
    generateHelp = true
)
public class TemplateInitCommand extends BaseCommand {

    @Option(name = "name", required = true, description = "The template name")
    public String name;

    @Option(name = "description", required = true, description = "The template description")
    public String description;

    @Option(name = "type", defaultValue = ProjectConfig.DEFAULT_TYPE, description = "The template type (e.g. 'application', 'service')")
    public String type;

    @Option(name = "license", defaultValue = ProjectConfig.DEFAULT_LICENSE, description = "The SPDX license identifier")
    public String license;

    @Option(name = "package-name", defaultValue = ProjectConfig.DEFAULT_PACKAGE_NAME, description = "The default Java package name")
    public String packageName;

    @OptionList(name = "label", description = "Labels for the template. Repeat the option or separate values with commas (e.g. --label spring-boot,http)")
    @Nullable
    public List<String> labels;

    @Option(name = "path", completeFallback = CompletionFallback.DIRECTORIES,
            description = "The directory to create project.yml in. Defaults to the current working directory")
    @Nullable
    public String path;

    @Option(name = "force", hasValue = false, description = "Overwrite an existing project.yml file")
    public boolean force;

    @Override
    protected void run(CliConsole console, CommandInvocation invocation) {
        Path projectPath = IoUtils.getProjectPath(path);

        ProjectConfig config = ProjectConfig.builder()
                .name(name)
                .description(description)
                .type(type)
                .license(license)
                .packageName(packageName)
                .labels(labels != null ? labels : List.of())
                .build();

        try {
            ProjectConfigWriter.writeToDirectory(config, projectPath, force);
        }
        catch (IllegalStateException ex) {
            throw new CliException(ex.getMessage());
        }
        catch (IOException ex) {
            throw new CliException("Failed to write %s: %s".formatted(ProjectConfigParser.CONFIG_FILE_NAME, ex.getMessage()), ex);
        }

        console.info("Template configuration written to %s".formatted(projectPath.resolve(ProjectConfigParser.CONFIG_FILE_NAME)));
    }

}
