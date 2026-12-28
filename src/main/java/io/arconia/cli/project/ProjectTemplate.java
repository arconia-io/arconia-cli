package io.arconia.cli.project;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.project.oci.ProjectAnnotations;
import io.arconia.cli.project.oci.ProjectConfig;

/**
 * A project template published as an OCI artifact: what a push report and a catalog record about it.
 *
 * @param name the name of the template
 * @param description what the template is for
 * @param type the type of project (e.g. {@code application})
 * @param license the SPDX license identifier, when known
 * @param labels the labels of the template
 * @param ref the OCI reference the template was published to
 * @param tag the version tag
 * @param digest the digest of the published artifact
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectTemplate(
        String name,
        String description,
        String type,
        @Nullable String license,
        List<String> labels,
        String ref,
        String tag,
        String digest
) {

    public ProjectTemplate {
        Assert.hasText(name, "name cannot be null or empty");
        Assert.hasText(ref, "ref cannot be null or empty");
        Assert.hasText(digest, "digest cannot be null or empty");
        description = description != null ? description : "";
        type = StringUtils.hasText(type) ? type : ProjectConfig.DEFAULT_TYPE;
        labels = labels != null ? List.copyOf(labels) : List.of();
        tag = tag != null ? tag : "";
    }

    /**
     * Builds a template from the annotations of its artifact, or of its entry in a catalog.
     *
     * @return the template, or {@code null} if the annotations do not have a title
     */
    @Nullable
    public static ProjectTemplate fromAnnotations(@Nullable Map<String, String> annotations, String ref, String digest) {
        if (annotations == null || !StringUtils.hasText(annotations.get(ArtifactAnnotations.OCI_TITLE))) {
            return null;
        }
        String labels = annotations.getOrDefault(ProjectAnnotations.PROJECT_LABELS, "");
        return new ProjectTemplate(
                annotations.get(ArtifactAnnotations.OCI_TITLE),
                annotations.get(ArtifactAnnotations.OCI_DESCRIPTION),
                annotations.get(ProjectAnnotations.PROJECT_TYPE),
                annotations.get(ArtifactAnnotations.OCI_LICENSES),
                Stream.of(labels.split(",")).map(String::strip).filter(StringUtils::hasText).toList(),
                ref,
                annotations.get(ArtifactAnnotations.OCI_VERSION),
                digest);
    }

    /**
     * Returns the annotations describing this template in a catalog.
     */
    public Map<String, String> toCatalogAnnotations() {
        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(ArtifactAnnotations.OCI_TITLE, name);
        annotations.put(ArtifactAnnotations.OCI_DESCRIPTION, description);
        annotations.put(ArtifactAnnotations.OCI_VERSION, tag);
        annotations.put(ArtifactAnnotations.OCI_REF_NAME, ref);
        if (StringUtils.hasText(license)) {
            annotations.put(ArtifactAnnotations.OCI_LICENSES, license);
        }
        annotations.put(ProjectAnnotations.PROJECT_TYPE, type);
        annotations.put(ProjectAnnotations.PROJECT_LABELS, String.join(",", labels));
        return annotations;
    }

    /**
     * Returns the reference to the exact artifact recorded for this template: its repository and digest.
     * The tag may have been published again since.
     */
    @JsonIgnore
    public String pinnedRef() {
        ContainerRef containerRef = ContainerRef.parse(ref);
        return "%s/%s@%s".formatted(containerRef.getRegistry(), containerRef.getFullRepository(), digest);
    }

}
