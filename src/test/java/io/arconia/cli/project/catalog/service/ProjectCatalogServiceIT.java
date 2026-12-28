package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import land.oras.Annotations;
import land.oras.ArtifactType;
import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Manifest;
import land.oras.ManifestDescriptor;
import land.oras.Registry;

import io.arconia.cli.OciIntegrationTests;
import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.core.CliException;
import io.arconia.cli.artifact.ArtifactInfo;
import io.arconia.cli.artifact.ArtifactMediaTypes;
import io.arconia.cli.artifact.ArtifactPublisher;
import io.arconia.cli.project.ProjectTemplate;
import io.arconia.cli.testsupport.TestConsole;
import io.arconia.cli.project.oci.ProjectAnnotations;
import io.arconia.cli.project.oci.ProjectConfig;
import io.arconia.cli.project.oci.ProjectMediaTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link ProjectCatalogService}.
 */
class ProjectCatalogServiceIT extends OciIntegrationTests {

    private static final ArtifactType CATALOG_TYPE = ArtifactType.from(ProjectMediaTypes.PROJECT_CATALOG_ARTIFACT_TYPE);

    @TempDir
    Path tempDir;

    private ProjectCatalogService service;
    private Registry registry;
    private String registryUrl;
    private TestConsole console;

    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("arconia.config.home", tempDir.resolve("config").toString());
        System.setProperty("arconia.cache.home", tempDir.resolve("cache").toString());

        registryUrl = zotContainer.getHost() + ":" + zotContainer.getMappedPort(5000);
        registry = Registry.builder()
                .withRegistry(registryUrl)
                .withInsecure(true)
                .withSkipTlsVerify(true)
                .build();

        console = new TestConsole();
        service = new ProjectCatalogService(registry, console);

        // Keep the tests away from the built-in catalog, which is fetched from the network.
        ProjectCatalogRegistry.load().withBuiltInCatalogDismissed(true).save();
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("arconia.config.home");
        System.clearProperty("arconia.cache.home");
    }

    @Test
    void addCatalogSavesToRegistryAndCache() throws IOException {
        String catalogRef = pushEmptyCatalog("spring-templates", "1.0.0");

        service.addCatalog("spring-templates", catalogRef);

        Index cached = ProjectCatalogCache.load("spring-templates");
        assertThat(cached).isNotNull();

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("spring-templates");
        assertThat(entry).isNotNull();
        assertThat(entry.name()).isEqualTo("spring-templates");
        assertThat(entry.ref()).isEqualTo(catalogRef);
        assertThat(entry.digest()).startsWith("sha256:");
    }

    @Test
    void removeCatalogDeletesFromRegistryAndCache() throws IOException {
        String catalogRef = pushEmptyCatalog("data-templates", "1.0.0");
        service.addCatalog("data-templates", catalogRef);

        service.removeCatalog("data-templates");

        Index cached = ProjectCatalogCache.load("data-templates");
        assertThat(cached).isNull();

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("data-templates");
        assertThat(entry).isNull();
    }

    @Test
    void removeCatalogFailsWhenNotRegistered() {
        assertThatThrownBy(() -> service.removeCatalog("nonexistent-catalog"))
                .isInstanceOf(CliException.class)
                .hasMessage("Catalog 'nonexistent-catalog' is not registered.");
    }

    @Test
    void removeBuiltInCatalogBeforeItWasRegisteredDismissesIt() throws IOException {
        ProjectCatalogRegistry.load().withBuiltInCatalogDismissed(false).save();

        service.removeCatalog(ProjectCatalogService.BUILT_IN_CATALOG_NAME);

        assertThat(ProjectCatalogRegistry.load().builtInCatalogDismissed()).isTrue();
    }

    @Test
    void addCatalogRejectsAnIndexThatIsNotACatalog() throws IOException {
        ContainerRef notACatalog = ContainerRef.parse("%s/test/catalogs/not-a-catalog".formatted(registryUrl)).withTag("1.0.0");
        registry.pushIndex(notACatalog, Index.fromManifests(List.of()));

        assertThatThrownBy(() -> service.addCatalog("not-a-catalog", notACatalog.toString()))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("is not a template catalog");
        assertThat(ProjectCatalogRegistry.load().find("not-a-catalog")).isNull();
        assertThat(ProjectCatalogCache.load("not-a-catalog")).isNull();
    }

    @Test
    void addCatalogRejectsATemplate() throws IOException {
        pushCatalogWithProjects("template-as-catalog", "1.0.0");

        assertThatThrownBy(() -> service.addCatalog("wrong", "%s/test/catalogs/template-as-catalog:my-api-1.0.0".formatted(registryUrl)))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("as a template catalog");
        assertThat(ProjectCatalogRegistry.load().find("wrong")).isNull();
    }

    @Test
    void findTemplateReturnsTheTemplateWithItsDigest() throws IOException {
        service.addCatalog("with-projects", pushCatalogWithProjects("find-templates", "1.0.0"));

        ProjectTemplate template = service.findTemplate("my-web");

        assertThat(template.ref()).isEqualTo("ghcr.io/org/projects/my-web:2.0.0");
        assertThat(template.labels()).containsExactly("typescript", "react");
        assertThat(template.pinnedRef()).isEqualTo("ghcr.io/org/projects/my-web@" + template.digest());
    }

    @Test
    void findTemplateFailsWhenNoCatalogHasIt() throws IOException {
        service.addCatalog("with-projects", pushCatalogWithProjects("find-none-templates", "1.0.0"));

        assertThatThrownBy(() -> service.findTemplate("unknown"))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("Template 'unknown' not found in the registered catalogs");
    }

    @Test
    void listAllCatalogsSkipsACatalogWithoutLocalCopy() throws IOException {
        service.addCatalog("first", pushCatalogWithProjects("list-all-first", "1.0.0"));
        service.addCatalog("second", pushEmptyCatalog("list-all-second", "1.0.0"));
        ProjectCatalogCache.delete("first");

        service.listAllCatalogs();

        assertThat(console.err()).contains("No local copy of catalog 'first'");
        assertThat(console.out()).contains("second (");
    }

    @Test
    void updateAllCatalogsContinuesAfterAFailure() throws IOException {
        String good = pushEmptyCatalog("update-all-good", "1.0.0");
        service.addCatalog("good", good);
        ProjectCatalogRegistry.load()
                .with(new ProjectCatalogRegistry.CatalogEntry("gone", "%s/test/catalogs/does-not-exist:latest".formatted(registryUrl),
                        "sha256:0000", java.time.Instant.EPOCH))
                .with(ProjectCatalogRegistry.load().find("good"))
                .save();
        ProjectCatalogCache.delete("good");

        assertThatThrownBy(() -> service.updateAllCatalogs())
                .isInstanceOf(CliException.class)
                .hasMessage("Could not update 1 of 2 catalogs: gone");

        assertThat(console.err()).contains("Cannot update catalog 'gone'");
        assertThat(ProjectCatalogCache.load("good")).isNotNull();
        assertThat(ProjectCatalogRegistry.load().catalogs()).hasSize(2);
    }

    @Test
    void updateCatalogRefreshesRegistryAndCache() throws IOException {
        String refV1 = pushEmptyCatalog("update-templates", "1.0.0");
        service.addCatalog("update-templates", refV1);
        ProjectCatalogRegistry.CatalogEntry catalogV1 = ProjectCatalogRegistry.load().find("update-templates");
        assertThat(catalogV1).isNotNull();
        String digestV1 = catalogV1.digest();

        String refV2 = pushCatalogWithAnnotations("update-templates", "1.1.0", Map.of("key", "value"));

        service.updateCatalog("update-templates");

        Index cached = ProjectCatalogCache.load("update-templates");
        assertThat(cached).isNotNull();

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("update-templates");
        assertThat(entry).isNotNull();
        assertThat(entry.ref()).isEqualTo(refV2);
        assertThat(entry.digest()).startsWith("sha256:");
        assertThat(entry.digest()).isNotEqualTo(digestV1);
    }

    @Test
    void updateCatalogMovesFromVersionToNewestVersionAndNotToLatest() throws IOException {
        String refV1 = pushEmptyCatalog("update-versioned", "1.0.0");
        String refV2 = pushCatalogWithAnnotations("update-versioned", "1.1.0", Map.of("key", "v2"));
        pushCatalogWithAnnotations("update-versioned", "latest", Map.of("key", "old"));
        service.addCatalog("update-versioned", refV1);

        service.updateCatalog("update-versioned");

        assertThat(ProjectCatalogRegistry.load().find("update-versioned").ref()).isEqualTo(refV2);
    }

    @Test
    void updateCatalogNeverMovesToLowerVersion() throws IOException {
        pushEmptyCatalog("update-highest", "1.0.0");
        String refV2 = pushCatalogWithAnnotations("update-highest", "2.0.0", Map.of("key", "v2"));
        service.addCatalog("update-highest", refV2);

        service.updateCatalog("update-highest");

        assertThat(ProjectCatalogRegistry.load().find("update-highest").ref()).isEqualTo(refV2);
    }

    @Test
    void updateCatalogFollowsMovingTagAndRefreshesItsContent() throws IOException {
        pushEmptyCatalog("update-moving", "1.0.0");
        String latestRef = pushCatalogWithAnnotations("update-moving", "latest", Map.of("key", "first"));
        service.addCatalog("update-moving", latestRef);
        String firstDigest = ProjectCatalogRegistry.load().find("update-moving").digest();
        pushCatalogWithAnnotations("update-moving", "latest", Map.of("key", "second"));

        service.updateCatalog("update-moving");

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("update-moving");
        assertThat(entry.ref()).isEqualTo(latestRef);
        assertThat(entry.digest()).isNotEqualTo(firstDigest);
    }

    @Test
    void updateCatalogFailsWhenNotRegistered() throws IOException {
        assertThatThrownBy(() -> service.updateCatalog("nonexistent-catalog"))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("nonexistent-catalog")
                .hasMessageContaining("not registered");

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("nonexistent-catalog");
        assertThat(entry).isNull();
    }

    @Test
    void listCatalogFailsWhenNotRegistered() throws IOException {
        assertThatThrownBy(() -> service.listCatalog("nonexistent-catalog"))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("nonexistent-catalog")
                .hasMessageContaining("not registered");

        ProjectCatalogRegistry.CatalogEntry entry = ProjectCatalogRegistry.load().find("nonexistent-catalog");
        assertThat(entry).isNull();
    }

    @Test
    void listCatalogDisplaysEmptyCatalog() throws IOException {
        String catalogRef = pushCatalogWithAnnotations("list-empty", "1.0.0",
                Map.of(ArtifactAnnotations.OCI_DESCRIPTION, "An empty catalog"));
        service.addCatalog("list-empty", catalogRef);
        console.clear();

        service.listCatalog("list-empty");

        String output = console.out();
        assertThat(output).contains("list-empty");
        assertThat(output).contains(catalogRef);
        assertThat(output).contains("An empty catalog");
        assertThat(output).contains("NAME");
        assertThat(output).contains("DESCRIPTION");
        assertThat(output).contains("TYPE");
        assertThat(output).contains("LABELS");
    }

    @Test
    void listCatalogDisplaysCatalogWithProjects() throws IOException {
        String catalogRef = pushCatalogWithProjects("list-projects", "1.0.0");
        service.addCatalog("list-projects", catalogRef);
        console.clear();

        service.listCatalog("list-projects");

        String output = console.out();
        assertThat(output).contains("list-projects");
        assertThat(output).contains("A catalog with projects");
        assertThat(output).contains("my-api");
        assertThat(output).contains("A REST API service");
        assertThat(output).contains("service");
        assertThat(output).contains("my-web");
        assertThat(output).contains("A web frontend");
        assertThat(output).contains("application");
    }

    private String pushEmptyCatalog(String name, String tag) {
        String ref = "%s/test/catalogs/%s".formatted(registryUrl, name);
        ContainerRef containerRef = ContainerRef.parse(ref).withTag(tag);
        registry.pushIndex(containerRef, Index.fromManifests(List.of()).withArtifactType(CATALOG_TYPE));
        return ref + ":" + tag;
    }

    private String pushCatalogWithAnnotations(String name, String tag, Map<String, String> annotations) {
        String ref = "%s/test/catalogs/%s".formatted(registryUrl, name);
        ContainerRef containerRef = ContainerRef.parse(ref).withTag(tag);
        registry.pushIndex(containerRef, Index.fromManifests(List.of()).withArtifactType(CATALOG_TYPE).withAnnotations(annotations));
        return "%s/%s:%s".formatted(containerRef.getRegistry(), containerRef.getFullRepository(), tag);
    }

    private String pushCatalogWithProjects(String catalogName, String tag) throws IOException {
        Path contentDir = tempDir.resolve("project-content");
        Files.createDirectories(contentDir);
        Files.writeString(contentDir.resolve("README.md"), "# Test project");

        // Push project manifests into the same repository as the catalog
        // (OCI registries require referenced manifests to exist in the same repo)
        String catalogRepo = "test/catalogs/%s".formatted(catalogName);
        ArtifactPublisher publisher = new ArtifactPublisher(registry);

        Manifest manifest1 = publisher.publish(buildProjectArtifactInfo(contentDir, catalogRepo,
                "my-api", "A REST API service", "service", List.of("java", "spring"), "my-api-1.0.0"));
        Manifest manifest2 = publisher.publish(buildProjectArtifactInfo(contentDir, catalogRepo,
                "my-web", "A web frontend", "application", List.of("typescript", "react"), "my-web-2.0.0"));

        // Build ManifestDescriptors with real digests
        ManifestDescriptor project1 = buildProjectDescriptor("my-api", "A REST API service", "service",
                "java,spring", "1.0.0", "ghcr.io/org/projects/my-api:1.0.0",
                manifest1.getDescriptor().getDigest(), manifest1.getDescriptor().getSize());
        ManifestDescriptor project2 = buildProjectDescriptor("my-web", "A web frontend", "application",
                "typescript,react", "2.0.0", "ghcr.io/org/projects/my-web:2.0.0",
                manifest2.getDescriptor().getDigest(), manifest2.getDescriptor().getSize());

        // Push the catalog index referencing the real manifests
        String ref = "%s/%s".formatted(registryUrl, catalogRepo);
        ContainerRef containerRef = ContainerRef.parse(ref).withTag(tag);
        Index index = Index.fromManifests(List.of(project1, project2))
                .withArtifactType(CATALOG_TYPE)
                .withAnnotations(Map.of(ArtifactAnnotations.OCI_DESCRIPTION, "A catalog with projects"));
        registry.pushIndex(containerRef, index);
        return "%s/%s:%s".formatted(containerRef.getRegistry(), containerRef.getFullRepository(), tag);
    }

    private ArtifactInfo buildProjectArtifactInfo(Path contentDir, String repo, String name, String description,
            String type, List<String> labels, String tag) {
        ProjectConfig config = ProjectConfig.builder()
                .name(name)
                .description(description)
                .type(type)
                .labels(labels)
                .build();

        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(ArtifactAnnotations.OCI_TITLE, name);
        annotations.put(ArtifactAnnotations.OCI_DESCRIPTION, description);
        annotations.put(ArtifactAnnotations.OCI_VERSION, tag);
        annotations.put(ProjectAnnotations.PROJECT_TYPE, type);
        annotations.put(ProjectAnnotations.PROJECT_LABELS, String.join(",", labels));

        return ArtifactInfo.builder()
                .config(config.toConfig())
                .annotations(Annotations.ofManifest(annotations))
                .path(contentDir)
                .containerRef(ContainerRef.parse("%s/%s:%s".formatted(registryUrl, repo, tag)))
                .artifactType(ArtifactType.from(ProjectMediaTypes.PROJECT_ARTIFACT_TYPE))
                .contentType(ProjectMediaTypes.PROJECT_ARTIFACT_CONTENT_LAYER)
                .build();
    }

    private static ManifestDescriptor buildProjectDescriptor(String name, String description, String type,
            String labels, String version, String refName, String digest, long size) {
        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(ArtifactAnnotations.OCI_TITLE, name);
        annotations.put(ArtifactAnnotations.OCI_DESCRIPTION, description);
        annotations.put(ArtifactAnnotations.OCI_VERSION, version);
        annotations.put(ArtifactAnnotations.OCI_REF_NAME, refName);
        annotations.put(ProjectAnnotations.PROJECT_TYPE, type);
        annotations.put(ProjectAnnotations.PROJECT_LABELS, labels);

        return ManifestDescriptor.of(ArtifactMediaTypes.IMAGE_MANIFEST, digest, size)
                .withAnnotations(annotations);
    }

}
