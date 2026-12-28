package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.DateTimeUtils;
import io.arconia.cli.utils.IoUtils;
import io.arconia.cli.utils.OciUtils;

/**
 * The skills or the collection published by a push, written to a file for later steps
 * such as publishing a collection, signing or provenance attestation.
 *
 * @param publishedAt when the artifacts were published
 * @param artifacts the published artifacts
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ArtifactPublishReport(
        String publishedAt,
        List<ArtifactEntry> artifacts
) {

    public static final String DEFAULT_SKILLS_FILENAME = "publish-skills-report.json";

    public static final String DEFAULT_COLLECTION_FILENAME = "publish-skills-collection-report.json";

    public ArtifactPublishReport {
        Assert.hasText(publishedAt, "publishedAt cannot be null or empty");
        Assert.notNull(artifacts, "artifacts cannot be null");
        artifacts = List.copyOf(artifacts);
    }

    /**
     * A published artifact.
     *
     * @param name the name of the skill or collection
     * @param ref the OCI reference it was published to, including the tag
     * @param version the version it was published with
     * @param digest the digest of the published artifact
     * @param description what it is for
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ArtifactEntry(
            String name,
            String ref,
            String version,
            String digest,
            @Nullable String description
    ) {

        public ArtifactEntry {
            Assert.hasText(name, "name cannot be empty");
            Assert.hasText(ref, "ref cannot be empty");
            Assert.hasText(version, "version cannot be empty");
            Assert.hasText(digest, "digest cannot be empty");
        }

        /**
         * Returns the reference to the exact artifact that was published: its repository and digest.
         */
        @JsonIgnore
        public String pinnedRef() {
            return "%s@%s".formatted(OciUtils.extractRepoBase(ref), digest);
        }

    }

    /**
     * Creates a report of artifacts published now.
     */
    public static ArtifactPublishReport of(List<ArtifactEntry> artifacts) {
        return new ArtifactPublishReport(DateTimeUtils.nowIso(), artifacts);
    }

    public void save(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        IoUtils.writeAtomically(path, JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    public static ArtifactPublishReport load(Path path) throws IOException {
        Assert.notNull(path, "path cannot be null");
        return JsonParser.fromJsonFile(path, ArtifactPublishReport.class);
    }

}
