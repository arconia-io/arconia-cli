package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Registry;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.utils.SemverUtils;

/**
 * Service for managing project catalogs.
 */
public final class ProjectCatalogService {

    public static final String BUILT_IN_CATALOG_NAME = "arconia-templates";

    public static final String BUILT_IN_CATALOG_REF = "ghcr.io/arconia-io/arconia-templates/catalog";

    private static final List<String> PROJECT_TABLE_HEADERS = List.of("NAME", "DESCRIPTION", "TYPE", "LABELS");

    private final Registry registry;
    private final CliConsole console;

    public ProjectCatalogService(Registry registry, CliConsole console) throws IOException {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Ensures the built-in Arconia project catalog is registered.
     * <p>
     * Auto-registers the built-in catalog if:
     * <ol>
     *   <li>The built-in catalog is not found in the registry</li>
     *   <li>The "builtInCatalogDismissed" flag is {@code false} or absent</li>
     * </ol>
     * Network failures are logged but do not block the caller.
     */
    public void ensureBuiltInCatalogRegistered() {
        try {
            ProjectCatalogRegistry.CatalogEntry existing =
                    ProjectCatalogRegistry.findCatalog(BUILT_IN_CATALOG_NAME);
            if (existing != null) {
                return;
            }

            ProjectCatalogRegistry registry = ProjectCatalogRegistry.load();
            if (registry.builtInCatalogDismissed()) {
                return;
            }

            console.info("Registering built-in catalog '%s'...".formatted(BUILT_IN_CATALOG_NAME));
            addCatalog(BUILT_IN_CATALOG_NAME, BUILT_IN_CATALOG_REF);
        }
        catch (Exception e) {
            console.verbose("Could not register built-in catalog: %s".formatted(e.getMessage()));
        }
    }

    /**
     * Adds a catalog to the registry and cache.
     */
    public void addCatalog(String catalogName, String catalogRef) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");
        Assert.hasText(catalogRef, "catalogRef cannot be null or empty");

        console.info("Adding catalog '%s'...".formatted(catalogName));
        Index index = registry.getIndex(ContainerRef.parse(catalogRef));
        ProjectCatalogCache.save(catalogName, index);
        console.verbose("Catalog '%s' saved to cache: %s".formatted(catalogName, ProjectCatalogCache.resolveCacheFileForCatalog(catalogName)));
        ProjectCatalogRegistry.addCatalog(ProjectCatalogRegistry.CatalogEntry.builder()
                        .name(catalogName)
                        .ref(catalogRef)
                        .digest(index.getDescriptor().getDigest())
                        .lastFetchedAt(Instant.now())
                        .build());

        if (BUILT_IN_CATALOG_NAME.equals(catalogName)) {
            ProjectCatalogRegistry currentRegistry = ProjectCatalogRegistry.load();
            if (currentRegistry.builtInCatalogDismissed()) {
                ProjectCatalogRegistry.save(currentRegistry.mutate()
                        .builtInCatalogDismissed(false)
                        .build());
            }
        }

        console.verbose("Catalog '%s' added to registry: %s.".formatted(catalogName, ProjectCatalogRegistry.registryPath()));
        console.info("Catalog '%s' added.".formatted(catalogName));
        console.info("OCI Artifact: %s".formatted(catalogRef));
        console.info("Digest: %s".formatted(index.getDescriptor().getDigest()));
    }

    /**
     * Updates a catalog in the registry and cache by re-fetching its OCI index.
     * If the catalog was registered with a version and a newer stable version exists,
     * the stored reference moves to it.
     */
    public void updateCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");

        ProjectCatalogRegistry.CatalogEntry existing = ProjectCatalogRegistry.findCatalog(catalogName);
        if (existing == null) {
            throw new CliException("Catalog '%s' is not registered. Run 'arconia template catalog add' to register it first.".formatted(catalogName));
        }

        // A reference with a digest is fixed. Otherwise, a catalog registered with a version moves to
        // the newest stable version, and one registered with another tag (e.g. 'latest') follows that tag.
        ContainerRef existingRef = ContainerRef.parse(existing.ref());
        String newRef = existing.ref();
        if (!StringUtils.hasText(existingRef.getDigest())) {
            String currentTag = StringUtils.hasText(existingRef.getTag()) ? existingRef.getTag() : "latest";
            Optional<String> newerVersion = SemverUtils.findNewerVersion(currentTag, registry.getTags(existingRef).tags());
            if (newerVersion.isPresent()) {
                newRef = "%s/%s:%s".formatted(existingRef.getRegistry(), existingRef.getFullRepository(), newerVersion.get());
            }
        }

        console.info("Updating catalog '%s'...".formatted(catalogName));
        Index index = registry.getIndex(ContainerRef.parse(newRef));
        ProjectCatalogCache.save(catalogName, index);
        console.verbose("Catalog '%s' saved to cache: %s".formatted(catalogName, ProjectCatalogCache.resolveCacheFileForCatalog(catalogName)));
        ProjectCatalogRegistry.addCatalog(ProjectCatalogRegistry.CatalogEntry.builder()
                .name(catalogName)
                .ref(newRef)
                .digest(index.getDescriptor().getDigest())
                .lastFetchedAt(Instant.now())
                .build());
        console.verbose("Catalog '%s' updated in registry: %s.".formatted(catalogName, ProjectCatalogRegistry.registryPath()));
        console.info("Catalog '%s' updated.".formatted(catalogName));
        console.info("OCI Artifact: %s".formatted(newRef));
        console.info("Digest: %s".formatted(index.getDescriptor().getDigest()));
    }

    /**
     * Removes a catalog from the registry and cache.
     */
    public void removeCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");
        console.info("Removing catalog '%s'...".formatted(catalogName));
        ProjectCatalogCache.delete(catalogName);
        ProjectCatalogRegistry.removeCatalog(catalogName);

        if (BUILT_IN_CATALOG_NAME.equals(catalogName)) {
            ProjectCatalogRegistry currentRegistry = ProjectCatalogRegistry.load();
            ProjectCatalogRegistry.save(currentRegistry.mutate()
                    .builtInCatalogDismissed(true)
                    .build());
        }

        console.info("Catalog '%s' removed.".formatted(catalogName));
    }

    /**
     * Lists all projects in a catalog.
     */
    public void listCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");

        var catalog = ProjectCatalogRegistry.findCatalog(catalogName);
        console.verbose("Catalog '%s' found in registry: %s".formatted(catalogName, catalog));
        if (catalog == null) {
            throw new CliException("Catalog '%s' is not registered. Run 'arconia template catalog add' to register it first.".formatted(catalogName));
        }

        var index = ProjectCatalogCache.load(catalogName);
        console.verbose("Catalog '%s' cache loaded: %s".formatted(catalogName, index != null));
        if (index == null) {
            throw new CliException("No cached data found for catalog '%s'. Run 'arconia template catalog add' to register it first.".formatted(catalogName));
        }

        var catalogCard = ProjectCatalogCard.builder()
                .header(ProjectCatalogHeader.builder()
                        .name(catalog.name())
                        .ref(catalog.ref())
                        .description(index.getAnnotations().get(ArtifactAnnotations.OCI_DESCRIPTION))
                        .build())
                .summaries(ProjectCatalogCache.toProjectSummaries(index))
                .build();

        printCatalogHeader(console, catalogCard.header());
        console.newLine();
        console.table(PROJECT_TABLE_HEADERS, toProjectRows(catalogCard.summaries()), 3);
    }

    private void printCatalogHeader(CliConsole console, ProjectCatalogHeader header) {
        console.info("%s (%s)".formatted(header.name(), header.ref()));
        if (StringUtils.hasText(header.description())) {
            console.info("   %s".formatted(header.description()));
        }
    }

    private List<List<String>> toProjectRows(List<ProjectCatalogSummary> summaries) {
        return summaries.stream()
                .map(s -> List.of(s.name(), s.description(), s.type(), String.join(", ", s.labels())))
                .toList();
    }

}
