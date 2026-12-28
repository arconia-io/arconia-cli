package io.arconia.cli.openrewrite;

import java.nio.file.Path;
import java.util.List;

import org.springframework.util.Assert;

import io.arconia.cli.build.BuildToolRunner;
import io.arconia.cli.core.CliConsole;

public class OpenRewriteRunner {

    private final BuildToolRunner buildToolRunner;

    public OpenRewriteRunner(CliConsole console, List<String> additionalParameters) {
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");
        this.buildToolRunner = BuildToolRunner.create(console, additionalParameters);
    }

    public OpenRewriteRunner(Path projectPath, CliConsole console, List<String> additionalParameters) {
        Assert.notNull(projectPath, "projectPath cannot be null");
        Assert.notNull(console, "console cannot be null");
        Assert.notNull(additionalParameters, "additionalParameters cannot be null");
        this.buildToolRunner = BuildToolRunner.create(projectPath, console, additionalParameters);
    }

    public void update(UpdateArguments updateArguments) {
        Assert.notNull(updateArguments, "updateArguments cannot be null");
        buildToolRunner.update(updateArguments);
    }

    public void rewriteRun(RewriteArguments rewriteArguments) {
        Assert.notNull(rewriteArguments, "rewriteArguments cannot be null");
        buildToolRunner.rewriteRun(rewriteArguments);
    }

    public void rewriteDiscover() {
        buildToolRunner.rewriteDiscover();
    }

}
