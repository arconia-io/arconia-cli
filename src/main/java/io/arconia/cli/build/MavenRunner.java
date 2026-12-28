package io.arconia.cli.build;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.openrewrite.OpenRewriteVersions;
import io.arconia.cli.openrewrite.RewriteArguments;
import io.arconia.cli.utils.IoUtils;

/**
 * {@link BuildToolRunner} implementation for Maven projects.
 */
public final class MavenRunner extends BuildToolRunner {

    private static final String NATIVE_COMPILE_GOAL = "native:compile";
    private static final String BUILD_IMAGE_GOAL = "spring-boot:build-image";
    private static final String REWRITE_PLUGIN = "org.openrewrite.maven:rewrite-maven-plugin:" + OpenRewriteVersions.MAVEN_PLUGIN;

    static final String ARCONIA_MIGRATIONS_GROUP_ID = "io.arconia.migrations";
    static final String LATEST_VERSION = "LATEST";

    public MavenRunner(CliConsole console, List<String> additionalParameters, Path projectPath) {
        super(console, additionalParameters, projectPath);
    }

    @Override
    public BuildTool getBuildTool() {
        return BuildTool.MAVEN;
    }

    @Override
    public void build(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructMavenCommand(buildArguments.nativeBuild() ? NATIVE_COMPILE_GOAL : "package", buildArguments));
    }

    @Override
    public void test(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructMavenCommand("test", buildArguments), Map.of(BootstrapMode.ENV_VAR_KEY, BootstrapMode.TEST.toString()));
    }

    @Override
    public void dev(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructMavenCommand(buildArguments.testClasspath() ? "spring-boot:test-run" : "spring-boot:run", buildArguments),
                Map.of(BootstrapMode.ENV_VAR_KEY, BootstrapMode.DEV.toString()));
    }

    @Override
    public void imageBuild(BuildArguments buildArguments) {
        Assert.notNull(buildArguments, "buildArguments cannot be null");
        call(constructMavenCommand(BUILD_IMAGE_GOAL, buildArguments));
    }

    @Override
    public void rewriteRun(RewriteArguments rewriteArguments) {
        Assert.notNull(rewriteArguments, "rewriteArguments cannot be null");
        call(constructRewriteRunCommand(rewriteArguments));
    }

    @Override
    public void rewriteDiscover() {
        call(constructRewriteDiscoverCommand());
    }

    @Override
    @Nullable
    protected File findWrapper() {
        return IoUtils.getBuildToolWrapper(projectPath, "mvnw", "mvnw.cmd");
    }

    /**
     * The Maven Daemon is preferred over Maven when both are installed.
     */
    @Override
    @Nullable
    protected File findExecutable() {
        File mavenDaemon = IoUtils.getExecutable("mvnd");
        return mavenDaemon != null ? mavenDaemon : IoUtils.getExecutable("mvn");
    }

    // Package-private for testability

    List<String> constructMavenCommand(String goal, BuildArguments buildArguments) {
        List<String> command = new ArrayList<>();
        command.add(mainCommand());

        if (buildArguments.clean()) {
            command.add("clean");
        }
        command.add(goal);

        if (buildArguments.nativeBuild()) {
            // Spring Boot defines a dedicated profile for running the tests as a native image.
            command.add(goal.equals("test") ? "-PnativeTest" : "-Pnative");
        }
        if (buildArguments.skipTests() || goal.equals(BUILD_IMAGE_GOAL)) {
            command.add("-DskipTests");
        }
        if (buildArguments.offline()) {
            command.add("--offline");
        }
        if (buildArguments.buildImageArguments() != null) {
            addBuildImageArguments(command, buildArguments.buildImageArguments());
        }

        command.addAll(additionalParameters);
        return command;
    }

    List<String> constructRewriteRunCommand(RewriteArguments rewriteArguments) {
        List<String> command = rewriteCommand(rewriteArguments.dryRun() ? "dryRun" : "run");

        command.add("-Drewrite.activeRecipes=" + rewriteArguments.rewriteRecipeName());

        List<String> coordinates = defaultRecipeCoordinates();
        if (StringUtils.hasText(rewriteArguments.rewriteRecipeLibrary())) {
            String recipeVersion = StringUtils.hasText(rewriteArguments.rewriteRecipeVersion())
                    ? rewriteArguments.rewriteRecipeVersion()
                    : LATEST_VERSION;
            String coordinate = "%s:%s".formatted(rewriteArguments.rewriteRecipeLibrary(), recipeVersion);
            coordinates.removeIf(existing -> existing.startsWith(rewriteArguments.rewriteRecipeLibrary() + ":"));
            coordinates.add(coordinate);
        }
        command.add("-Drewrite.recipeArtifactCoordinates=" + String.join(",", coordinates));

        if (rewriteArguments.rewriteConfigFile() != null) {
            command.add("-Drewrite.configLocation=" + rewriteArguments.rewriteConfigFile().toAbsolutePath());
        }
        command.add("-Drewrite.exportDatatables=true");

        command.addAll(additionalParameters);
        return command;
    }

    List<String> constructRewriteDiscoverCommand() {
        List<String> command = rewriteCommand("discover");
        command.add("-Drewrite.recipeArtifactCoordinates=" + String.join(",", defaultRecipeCoordinates()));
        command.addAll(additionalParameters);
        return command;
    }

    private List<String> rewriteCommand(String goal) {
        List<String> command = new ArrayList<>();
        command.add(mainCommand());
        command.add("-U");
        command.add(REWRITE_PLUGIN + ":" + goal);
        return command;
    }

    private static List<String> defaultRecipeCoordinates() {
        List<String> coordinates = new ArrayList<>();
        coordinates.add(ARCONIA_MIGRATIONS_GROUP_ID + ":rewrite-arconia:" + LATEST_VERSION);
        coordinates.add(ARCONIA_MIGRATIONS_GROUP_ID + ":rewrite-docling:" + LATEST_VERSION);
        coordinates.add(ARCONIA_MIGRATIONS_GROUP_ID + ":rewrite-spring:" + LATEST_VERSION);
        coordinates.add(ARCONIA_MIGRATIONS_GROUP_ID + ":rewrite-testing:" + LATEST_VERSION);
        coordinates.add("org.openrewrite:rewrite-java:" + OpenRewriteVersions.CORE);
        coordinates.add("org.openrewrite.recipe:rewrite-java-dependencies:" + OpenRewriteVersions.JAVA_DEPENDENCIES);
        return coordinates;
    }

    private static void addBuildImageArguments(List<String> command, BuildImageArguments imageArguments) {
        if (StringUtils.hasText(imageArguments.imageName())) {
            command.add("-Dspring-boot.build-image.imageName=%s".formatted(imageArguments.imageName()));
        }
        if (StringUtils.hasText(imageArguments.builderImage())) {
            command.add("-Dspring-boot.build-image.builder=%s".formatted(imageArguments.builderImage()));
        }
        if (StringUtils.hasText(imageArguments.runImage())) {
            command.add("-Dspring-boot.build-image.runImage=%s".formatted(imageArguments.runImage()));
        }
        if (imageArguments.cleanCache()) {
            command.add("-Dspring-boot.build-image.cleanCache=true");
        }
        if (imageArguments.publishImage()) {
            command.add("-Dspring-boot.build-image.publish=true");
        }
        if (!CollectionUtils.isEmpty(imageArguments.imagePlatforms()) && imageArguments.imagePlatforms().size() == 1) {
            command.add("-Dspring-boot.build-image.imagePlatform=%s".formatted(imageArguments.imagePlatforms().getFirst()));
        }
    }

}
