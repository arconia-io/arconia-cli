package io.arconia.cli.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;

import org.springframework.util.Assert;
import org.springframework.util.FileSystemUtils;

import land.oras.Registry;

import io.arconia.cli.artifact.ArtifactDownloader;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.project.catalog.service.ProjectCatalogService;
import io.arconia.cli.project.oci.ProjectConfigParser;
import io.arconia.cli.utils.IoUtils;

/**
 * Creates a new project from a template.
 */
public final class ProjectCreator {

    private static final String RECIPE_RESOURCE = "recipes/project-customization.yml";

    private final Registry registry;
    private final CliConsole console;

    public ProjectCreator(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");

        this.registry = registry;
        this.console = console;
    }

    /**
     * Creates a new project from the given template.
     */
    public void create(ProjectCreateArguments arguments, String templateName, Path targetParentDirectory) throws IOException {
        Assert.notNull(arguments, "arguments cannot be null");
        Assert.hasText(templateName, "templateName cannot be null or empty");
        Assert.notNull(targetParentDirectory, "targetParentDirectory cannot be null");

        String templateRef = resolveTemplateRef(templateName);

        console.info("Creating project '%s' from template '%s'...".formatted(arguments.name(), templateName));

        Path projectDirectory = new ArtifactDownloader(registry).download(arguments.name(), templateRef, targetParentDirectory);
        try {
            customize(projectDirectory, arguments);
        }
        catch (IOException | RuntimeException ex) {
            // The directory was created by this command: do not leave a half-customized project behind.
            FileSystemUtils.deleteRecursively(projectDirectory);
            throw ex;
        }

        console.newLine();
        console.info("Project '%s' created".formatted(arguments.name()));
        console.info("Path: %s".formatted(projectDirectory));
    }

    private void customize(Path projectDirectory, ProjectCreateArguments arguments) throws IOException {
        String templatePackageName = ProjectConfigParser.parseFromDirectory(projectDirectory).packageName();

        console.info("Applying template customization...");
        console.newLine();

        Path recipe = IoUtils.createTempFile("project-customization", ".yml");
        try {
            Files.writeString(recipe, renderRecipe(readRecipeTemplate(), arguments, templatePackageName));
            BuildToolRunner.create(projectDirectory, console, List.of()).rewriteRun(RewriteArguments.builder()
                    .rewriteRecipeName("io.arconia.rewrite.CustomizeProjectTemplate")
                    .rewriteConfigFile(recipe)
                    .build());
        }
        finally {
            Files.deleteIfExists(recipe);
        }

        // The recipe moves the sources to the new package: remove what is left of the template.
        String packageRoot = templatePackageName.split("\\.")[0];
        IoUtils.deleteEmptyDirectoriesRecursively(projectDirectory.resolve("src/main/java").resolve(packageRoot));
        IoUtils.deleteEmptyDirectoriesRecursively(projectDirectory.resolve("src/test/java").resolve(packageRoot));
        Files.deleteIfExists(projectDirectory.resolve(ProjectConfigParser.CONFIG_FILE_NAME));
    }

    /**
     * Fills in the customization recipe. Each value is escaped for the place it is written to:
     * a double-quoted YAML string and, for the Gradle build files, a regular expression replacement
     * producing a double-quoted Groovy or Kotlin string.
     */
    static String renderRecipe(String recipeTemplate, ProjectCreateArguments arguments, String templatePackageName) {
        return recipeTemplate
                .replace("${{name}}", yaml(arguments.name()))
                .replace("${{group}}", yaml(arguments.group()))
                .replace("${{oldPackageName}}", yaml(templatePackageName))
                .replace("${{packageName}}", yaml(arguments.packageName()))
                .replace("${{description}}", yaml(arguments.description()))
                .replace("${{gradleDescription}}", yaml(Matcher.quoteReplacement(gradleString(arguments.description()))));
    }

    private static String yaml(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String gradleString(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$");
    }

    private static String readRecipeTemplate() throws IOException {
        try (var resource = ProjectCreator.class.getClassLoader().getResourceAsStream(RECIPE_RESOURCE)) {
            if (resource == null) {
                throw new IOException("Resource not found: " + RECIPE_RESOURCE);
            }
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String resolveTemplateRef(String templateName) throws IOException {
        if (templateName.contains("/")) {
            return templateName;
        }
        // A catalog records the digest of each template: use it, as the tag may have been published again since.
        return new ProjectCatalogService(registry, console).findTemplate(templateName).pinnedRef();
    }

}
