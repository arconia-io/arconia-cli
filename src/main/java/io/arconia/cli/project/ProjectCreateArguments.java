package io.arconia.cli.project;

import java.util.Locale;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * What a new project is customized with when it is created from a template.
 *
 * @param name the name of the project
 * @param description the description of the project
 * @param group the group ID of the project
 * @param packageName the base Java package of the project
 */
public record ProjectCreateArguments(
        String name,
        String description,
        String group,
        String packageName
) {

    private static final Pattern JAVA_PACKAGE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");

    private static final Pattern GROUP = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]*");

    public ProjectCreateArguments {
        Assert.hasText(name, "name cannot be null or empty");
        Assert.hasText(description, "description cannot be null or empty");
        Assert.hasText(group, "group cannot be null or empty");
        Assert.hasText(packageName, "packageName cannot be null or empty");
        if (!GROUP.matcher(group).matches()) {
            throw new IllegalArgumentException("'%s' is not a valid group ID. Use letters, digits, '.', '-' and '_' (e.g. com.example)".formatted(group));
        }
        if (!JAVA_PACKAGE.matcher(packageName).matches()) {
            throw new IllegalArgumentException("'%s' is not a valid Java package name (e.g. com.example.demo)".formatted(packageName));
        }
        if (description.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("The description must be a single line of text");
        }
    }

    /**
     * Creates the arguments, deriving the ones that are not given: the description defaults to the name,
     * and the package name to the group followed by the name, turned into valid Java package names.
     *
     * @throws IllegalArgumentException if a value is not valid
     */
    public static ProjectCreateArguments of(String name, @Nullable String description, String group, @Nullable String packageName) {
        Assert.hasText(name, "name cannot be null or empty");
        Assert.hasText(group, "group cannot be null or empty");
        return new ProjectCreateArguments(name,
                StringUtils.hasText(description) ? description : name,
                group,
                StringUtils.hasText(packageName) ? packageName : toPackageName(group + "." + name));
    }

    /**
     * Turns a dotted name into a Java package name: lower case, without the characters
     * a package segment cannot have, and with segments that would start with a digit prefixed by {@code _}.
     */
    static String toPackageName(String dottedName) {
        StringBuilder packageName = new StringBuilder();
        for (String part : dottedName.toLowerCase(Locale.ROOT).split("\\.")) {
            String segment = part.replaceAll("[^a-z0-9_]", "");
            if (segment.isEmpty()) {
                continue;
            }
            if (Character.isDigit(segment.charAt(0))) {
                segment = "_" + segment;
            }
            if (!packageName.isEmpty()) {
                packageName.append('.');
            }
            packageName.append(segment);
        }
        return packageName.toString();
    }

}
