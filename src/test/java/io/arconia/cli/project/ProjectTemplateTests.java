package io.arconia.cli.project;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.project.oci.ProjectAnnotations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectTemplate}.
 */
class ProjectTemplateTests {

    private static final String DIGEST = "sha256:abc123";

    @Test
    void fromAnnotationsReadsEveryField() {
        ProjectTemplate template = ProjectTemplate.fromAnnotations(Map.of(
                ArtifactAnnotations.OCI_TITLE, "server-http",
                ArtifactAnnotations.OCI_DESCRIPTION, "An HTTP server",
                ArtifactAnnotations.OCI_VERSION, "1.2.0",
                ArtifactAnnotations.OCI_LICENSES, "Apache-2.0",
                ProjectAnnotations.PROJECT_TYPE, "service",
                ProjectAnnotations.PROJECT_LABELS, "spring-boot, http"), "ghcr.io/acme/templates/server-http:1.2.0", DIGEST);

        assertThat(template).isEqualTo(new ProjectTemplate("server-http", "An HTTP server", "service", "Apache-2.0",
                List.of("spring-boot", "http"), "ghcr.io/acme/templates/server-http:1.2.0", "1.2.0", DIGEST));
    }

    @Test
    void fromAnnotationsToleratesMissingOptionalAnnotations() {
        ProjectTemplate template = ProjectTemplate.fromAnnotations(Map.of(ArtifactAnnotations.OCI_TITLE, "server-http"),
                "ghcr.io/acme/templates/server-http", DIGEST);

        assertThat(template).isNotNull();
        assertThat(template.description()).isEmpty();
        assertThat(template.type()).isEqualTo("application");
        assertThat(template.license()).isNull();
        assertThat(template.labels()).isEmpty();
        assertThat(template.tag()).isEmpty();
    }

    @Test
    void fromAnnotationsWithoutTitleIsNotATemplate() {
        assertThat(ProjectTemplate.fromAnnotations(null, "ghcr.io/acme/app", DIGEST)).isNull();
        assertThat(ProjectTemplate.fromAnnotations(Map.of(), "ghcr.io/acme/app", DIGEST)).isNull();
    }

    @Test
    void catalogAnnotationsRoundTrip() {
        ProjectTemplate template = new ProjectTemplate("server-http", "An HTTP server", "service", "Apache-2.0",
                List.of("spring-boot", "http"), "ghcr.io/acme/templates/server-http:1.2.0", "1.2.0", DIGEST);

        Map<String, String> annotations = template.toCatalogAnnotations();

        assertThat(annotations).containsEntry(ArtifactAnnotations.OCI_REF_NAME, template.ref());
        assertThat(ProjectTemplate.fromAnnotations(annotations, annotations.get(ArtifactAnnotations.OCI_REF_NAME), DIGEST))
                .isEqualTo(template);
    }

    @Test
    void pinnedRefUsesTheDigestInsteadOfTheTag() {
        ProjectTemplate template = new ProjectTemplate("server-http", "", "service", null, List.of(),
                "localhost:5000/acme/templates/server-http:1.2.0", "1.2.0", DIGEST);

        assertThat(template.pinnedRef()).isEqualTo("localhost:5000/acme/templates/server-http@" + DIGEST);
    }

    @Test
    void nameRefAndDigestAreRequired() {
        assertThatThrownBy(() -> new ProjectTemplate("", "d", "t", null, List.of(), "ref", "1", DIGEST))
                .hasMessageContaining("name cannot be null or empty");
        assertThatThrownBy(() -> new ProjectTemplate("n", "d", "t", null, List.of(), "", "1", DIGEST))
                .hasMessageContaining("ref cannot be null or empty");
        assertThatThrownBy(() -> new ProjectTemplate("n", "d", "t", null, List.of(), "ref", "1", null))
                .hasMessageContaining("digest cannot be null or empty");
    }

}
