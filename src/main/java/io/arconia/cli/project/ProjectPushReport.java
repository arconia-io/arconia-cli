package io.arconia.cli.project;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.util.Assert;

import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The templates published by a push, written to a file for later steps such as publishing a catalog.
 *
 * @param artifacts the published templates
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectPushReport(List<ProjectTemplate> artifacts) {

    public static final String DEFAULT_FILENAME = "template-push-report.json";

    public ProjectPushReport {
        Assert.notNull(artifacts, "artifacts cannot be null");
        artifacts = List.copyOf(artifacts);
    }

    public void save(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    public static ProjectPushReport load(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        return JsonParser.fromJsonFile(path, ProjectPushReport.class);
    }

}
