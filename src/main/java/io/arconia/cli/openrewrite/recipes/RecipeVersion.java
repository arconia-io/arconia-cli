package io.arconia.cli.openrewrite.recipes;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * The target version of an update, as far as recipes are concerned: recipes exist
 * per major and minor version, so the patch version and any qualifier are ignored.
 *
 * @param major the major version
 * @param minor the minor version
 */
record RecipeVersion(String major, String minor) {

    private static final Pattern VERSION_PATTERN = Pattern.compile("^(\\d+)\\.(\\d+)(?:[.-].*)?$");

    /**
     * Parses a version such as {@code 4.1}, {@code 4.1.2} or {@code 4.1.0-M3}.
     *
     * @param version the version given by the user
     * @param product the name of what is being updated, for the error message (e.g. "Spring Boot")
     * @throws IllegalArgumentException if the version does not start with a major and a minor number
     */
    static RecipeVersion parse(@Nullable String version, String product) {
        Matcher matcher = VERSION_PATTERN.matcher(version != null ? version.strip() : "");
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                "Invalid %s version '%s'. Expected <major>.<minor>, for example 4.1.".formatted(product, version));
        }
        return new RecipeVersion(matcher.group(1), matcher.group(2));
    }

}
