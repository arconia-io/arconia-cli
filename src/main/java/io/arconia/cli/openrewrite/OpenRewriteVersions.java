package io.arconia.cli.openrewrite;

/**
 * The versions of OpenRewrite used to run recipes.
 * <p>
 * They are pinned so that the CLI behaves the same over time. Only the Arconia
 * migration recipes are resolved at their latest version.
 */
public final class OpenRewriteVersions {

    public static final String GRADLE_PLUGIN = "7.39.0";

    public static final String MAVEN_PLUGIN = "6.46.1";

    /**
     * The version of the OpenRewrite core modules (rewrite-java, rewrite-gradle, rewrite-maven).
     * The Gradle init script pins the same version.
     */
    public static final String CORE = "8.90.4";

    public static final String JAVA_DEPENDENCIES = "1.60.2";

    private OpenRewriteVersions() {}

}
