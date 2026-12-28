package io.arconia.cli.openrewrite.recipes;

import org.jspecify.annotations.Nullable;

import io.arconia.cli.build.BuildTool;
import io.arconia.cli.openrewrite.OpenRewriteVersions;

/**
 * The OpenRewrite recipes behind the update commands of the CLI.
 */
public enum UpdateRecipe {

    FRAMEWORK("Arconia", "io.arconia.migrations:rewrite-arconia", null, "io.arconia.rewrite.framework.UpgradeArconia_%1$s_%2$s", null),
    SPRING_AI("Spring AI", "io.arconia.migrations:rewrite-spring", null, "io.arconia.rewrite.spring.ai.UpgradeSpringAi_%1$s_%2$s", null),
    SPRING_BOOT("Spring Boot", "io.arconia.migrations:rewrite-spring", null, "io.arconia.rewrite.spring.boot%1$s.UpgradeSpringBoot_%1$s_%2$s", null),
    GRADLE("Gradle", "org.openrewrite:rewrite-gradle", OpenRewriteVersions.CORE, "org.openrewrite.gradle.UpdateGradleWrapper", BuildTool.GRADLE),
    MAVEN("Maven", "org.openrewrite:rewrite-maven", OpenRewriteVersions.CORE, "org.openrewrite.maven.UpdateMavenWrapper", BuildTool.MAVEN);

    private final String product;
    private final String library;
    @Nullable
    private final String libraryVersion;
    private final String recipeNamePattern;
    @Nullable
    private final BuildTool buildTool;

    UpdateRecipe(String product, String library, @Nullable String libraryVersion, String recipeNamePattern, @Nullable BuildTool buildTool) {
        this.product = product;
        this.library = library;
        this.libraryVersion = libraryVersion;
        this.recipeNamePattern = recipeNamePattern;
        this.buildTool = buildTool;
    }

    /**
     * The name of what the recipe updates (e.g. "Spring Boot").
     */
    public String product() {
        return product;
    }

    /**
     * The Maven coordinates (group and artifact) of the library containing the recipe.
     */
    public String library() {
        return library;
    }

    /**
     * The version of the library to use, or {@code null} for the latest one.
     */
    @Nullable
    public String libraryVersion() {
        return libraryVersion;
    }

    /**
     * The build tool the recipe is for, or {@code null} if it applies to any project.
     */
    @Nullable
    public BuildTool buildTool() {
        return buildTool;
    }

    /**
     * Whether the recipe depends on the version to update to.
     */
    public boolean requiresTargetVersion() {
        return recipeNamePattern.contains("%");
    }

    /**
     * The name of the recipe updating to the given version.
     *
     * @param targetVersion the version to update to, ignored by recipes that do not depend on it
     * @throws IllegalArgumentException if the recipe needs a target version and the given one is not valid
     */
    public String recipeName(@Nullable String targetVersion) {
        if (!requiresTargetVersion()) {
            return recipeNamePattern;
        }
        RecipeVersion version = RecipeVersion.parse(targetVersion, product);
        return recipeNamePattern.formatted(version.major(), version.minor());
    }

}
