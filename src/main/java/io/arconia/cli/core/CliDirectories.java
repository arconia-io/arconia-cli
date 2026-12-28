package io.arconia.cli.core;

import java.nio.file.Path;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import io.arconia.cli.utils.SystemUtils;

/**
 * Where the CLI keeps its own files on the user's machine.
 * <p>
 * Each area of the CLI (e.g. {@code projects}) has a directory for configuration and one for cached data,
 * resolved in this order:
 * <ol>
 *   <li>the {@code arconia.config.home} or {@code arconia.cache.home} system property;</li>
 *   <li>{@code XDG_CONFIG_HOME} or {@code XDG_CACHE_HOME}, on every platform;</li>
 *   <li>{@code %APPDATA%} or {@code %LOCALAPPDATA%}, on Windows;</li>
 *   <li>{@code ~/.config} or {@code ~/.cache}.</li>
 * </ol>
 * In each case the directory is {@code arconia/<area>} below that location.
 */
public final class CliDirectories {

    private CliDirectories() {}

    /**
     * Returns the directory holding the configuration of the given area.
     */
    public static Path config(String area) {
        return resolve(area, "arconia.config.home", "XDG_CONFIG_HOME", "APPDATA", ".config");
    }

    /**
     * Returns the directory holding the cached data of the given area.
     */
    public static Path cache(String area) {
        return resolve(area, "arconia.cache.home", "XDG_CACHE_HOME", "LOCALAPPDATA", ".cache");
    }

    private static Path resolve(String area, String property, String xdgVariable, String windowsVariable, String homeDirectory) {
        Assert.hasText(area, "area cannot be null or empty");

        String override = System.getProperty(property);
        if (StringUtils.hasText(override)) {
            return Path.of(override, area);
        }
        String base = firstWithText(System.getenv(xdgVariable), SystemUtils.isWindows() ? System.getenv(windowsVariable) : null);
        if (base == null) {
            base = Path.of(System.getProperty("user.home"), homeDirectory).toString();
        }
        return Path.of(base, "arconia", area);
    }

    @Nullable
    private static String firstWithText(@Nullable String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

}
