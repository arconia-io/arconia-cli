package io.arconia.cli.project.catalog;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.util.Assert;

import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The catalog published by a push, written to a file for later steps.
 *
 * @param artifacts the published catalogs
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectCatalogPushReport(List<ArtifactEntry> artifacts) {

    public static final String DEFAULT_FILENAME = "template-catalog-push-report.json";

    public ProjectCatalogPushReport {
        Assert.notNull(artifacts, "artifacts cannot be null");
        artifacts = List.copyOf(artifacts);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ArtifactEntry(String name, String description, String ref, String tag, String digest) {

        public ArtifactEntry {
            Assert.hasText(name, "name cannot be null or empty");
            Assert.hasText(description, "description cannot be null or empty");
            Assert.hasText(ref, "ref cannot be null or empty");
            Assert.hasText(tag, "tag cannot be null or empty");
            Assert.hasText(digest, "digest cannot be null or empty");
        }

    }

    public void save(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    public static ProjectCatalogPushReport load(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        return JsonParser.fromJsonFile(path, ProjectCatalogPushReport.class);
    }

}
