package io.arconia.cli.command.options;

import java.util.List;

import org.aesh.command.option.Arguments;
import org.jspecify.annotations.Nullable;

/**
 * Additional parameters passed as-is to the tool a command delegates to.
 * <p>
 * They are given after the {@code --} separator, which marks the end of the
 * options of the command (e.g. {@code arconia build --clean -- --info}).
 */
public class PassthroughOptions {

    @Arguments(paramLabel = "param",
               description = "Additional parameters passed as they are to the underlying tool. Put them after '--' (e.g. '-- --info')")
    @Nullable
    public List<String> params;

    public List<String> getParams() {
        return params != null ? params : List.of();
    }

}
