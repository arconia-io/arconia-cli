package io.arconia.cli.project.catalog.service;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Registry;
import land.oras.exception.OrasException;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.ProjectTemplate;
import io.arconia.cli.project.catalog.service.ProjectCatalogRegistry.CatalogEntry;
import io.arconia.cli.project.oci.ProjectMediaTypes;
import io.arconia.cli.utils.OciUtils;
import io.arconia.cli.utils.SemverUtils;

/**
 * Manages the template catalogs registered on this machine: the registry listing them
 * and the local copy of each catalog.
 * <p>
 * The built-in Arconia catalog is registered the first time the registered catalogs are needed,
 * unless the user removed it.
 */
public final class ProjectCatalogService {

    public static final String BUILT_IN_CATALOG_NAME = "arconia-templates";
    public static final String BUILT_IN_CATALOG_REF = "ghcr.io/arconia-io/arconia-templates/catalog";

    private static final List<String> TEMPLATE_TABLE_HEADERS = List.of("NAME", "DESCRIPTION", "TYPE", "LABELS");

    private final Registry registry;
    private final CliConsole console;

    public ProjectCatalogService(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Registers a catalog, replacing the one registered with the same name.
     */
    public void addCatalog(String catalogName, String catalogRef) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");
        Assert.hasText(catalogRef, "catalogRef cannot be null or empty");

        ProjectCatalogRegistry catalogs = ProjectCatalogRegistry.load();
        CatalogEntry entry = fetch(catalogName, catalogRef);
        if (BUILT_IN_CATALOG_NAME.equals(catalogName)) {
            catalogs = catalogs.withBuiltInCatalogDismissed(false);
        }
        catalogs.with(entry).save();

        console.info("Catalog '%s' added.".formatted(catalogName));
        console.info("OCI Artifact: %s".formatted(entry.ref()));
        console.info("Digest: %s".formatted(entry.digest()));
    }

    /**
     * Fetches the given catalog again. A catalog registered with a version moves to the newest stable version.
     */
    public void updateCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");

        ProjectCatalogRegistry catalogs = ProjectCatalogRegistry.load();
        catalogs.with(update(require(catalogs, catalogName))).save();
    }

    /**
     * Fetches every registered catalog again. A catalog that cannot be updated does not stop the others.
     */
    public void updateAllCatalogs() throws IOException {
        ProjectCatalogRegistry catalogs = loadWithBuiltInCatalog();
        if (catalogs.catalogs().isEmpty()) {
            console.info("No template catalogs registered. Run 'arconia template catalog add' to register one.");
            return;
        }

        List<String> failed = new ArrayList<>();
        for (CatalogEntry entry : catalogs.catalogs()) {
            try {
                catalogs = catalogs.with(update(entry));
            }
            catch (IOException | RuntimeException ex) {
                console.warn("Cannot update catalog '%s': %s".formatted(entry.name(), ex.getMessage()));
                failed.add(entry.name());
            }
            console.newLine();
        }
        catalogs.save();

        if (!failed.isEmpty()) {
            throw new CliException("Could not update %d of %d catalogs: %s".formatted(
                    failed.size(), catalogs.catalogs().size(), String.join(", ", failed)));
        }
    }

    public void removeCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");

        ProjectCatalogRegistry catalogs = ProjectCatalogRegistry.load();
        boolean builtIn = BUILT_IN_CATALOG_NAME.equals(catalogName);
        // The built-in catalog can be removed before it was ever registered, so that it never is.
        if (catalogs.find(catalogName) == null && !(builtIn && !catalogs.builtInCatalogDismissed())) {
            throw new CliException("Catalog '%s' is not registered.".formatted(catalogName));
        }

        ProjectCatalogCache.delete(catalogName);
        catalogs = catalogs.without(catalogName);
        if (builtIn) {
            catalogs = catalogs.withBuiltInCatalogDismissed(true);
        }
        catalogs.save();

        console.info("Catalog '%s' removed.".formatted(catalogName));
    }

    /**
     * Prints the templates of the given catalog.
     */
    public void listCatalog(String catalogName) throws IOException {
        Assert.hasText(catalogName, "catalogName cannot be null or empty");
        print(require(ProjectCatalogRegistry.load(), catalogName));
    }

    /**
     * Prints the templates of every registered catalog.
     */
    public void listAllCatalogs() throws IOException {
        ProjectCatalogRegistry catalogs = loadWithBuiltInCatalog();
        if (catalogs.catalogs().isEmpty()) {
            console.info("No template catalogs registered. Run 'arconia template catalog add' to register one.");
            return;
        }
        for (CatalogEntry entry : catalogs.catalogs()) {
            try {
                print(entry);
            }
            catch (CliException ex) {
                console.warn(ex.getMessage());
            }
            console.newLine();
        }
    }

    /**
     * Finds a template by name in the registered catalogs, in the order they were registered.
     */
    public ProjectTemplate findTemplate(String templateName) throws IOException {
        Assert.hasText(templateName, "templateName cannot be null or empty");

        for (CatalogEntry entry : loadWithBuiltInCatalog().catalogs()) {
            Index index = ProjectCatalogCache.load(entry.name());
            if (index == null) {
                continue;
            }
            Optional<ProjectTemplate> template = ProjectCatalogCache.templates(index).stream()
                    .filter(candidate -> candidate.name().equals(templateName))
                    .findFirst();
            if (template.isPresent()) {
                console.verbose("Template '%s' found in catalog '%s': %s".formatted(templateName, entry.name(), template.get().ref()));
                return template.get();
            }
        }
        throw new CliException("Template '%s' not found in the registered catalogs. Run 'arconia template list' to see the available templates, or use a full OCI reference."
                .formatted(templateName));
    }

    private ProjectCatalogRegistry loadWithBuiltInCatalog() throws IOException {
        ProjectCatalogRegistry catalogs = ProjectCatalogRegistry.load();
        if (catalogs.find(BUILT_IN_CATALOG_NAME) != null || catalogs.builtInCatalogDismissed()) {
            return catalogs;
        }
        try {
            catalogs = catalogs.with(fetch(BUILT_IN_CATALOG_NAME, BUILT_IN_CATALOG_REF));
            catalogs.save();
            console.verbose("Registered the built-in catalog '%s' (%s)".formatted(BUILT_IN_CATALOG_NAME, BUILT_IN_CATALOG_REF));
        }
        catch (IOException | RuntimeException ex) {
            console.warn("Cannot fetch the built-in template catalog '%s': %s".formatted(BUILT_IN_CATALOG_NAME, ex.getMessage()));
        }
        return catalogs;
    }

    private CatalogEntry update(CatalogEntry entry) throws IOException {
        // A reference with a digest is fixed. Otherwise, a catalog registered with a version moves to
        // the newest stable version, and one registered with another tag (e.g. 'latest') follows that tag.
        ContainerRef currentRef = ContainerRef.parse(entry.ref());
        String newRef = entry.ref();
        if (!StringUtils.hasText(currentRef.getDigest())) {
            String currentTag = StringUtils.hasText(currentRef.getTag()) ? currentRef.getTag() : OciUtils.DEFAULT_TAG;
            Optional<String> newerVersion = SemverUtils.findNewerVersion(currentTag, registry.getTags(currentRef).tags());
            if (newerVersion.isPresent()) {
                newRef = "%s/%s:%s".formatted(currentRef.getRegistry(), currentRef.getFullRepository(), newerVersion.get());
            }
        }

        CatalogEntry updated = fetch(entry.name(), newRef);

        console.info(updated.digest().equals(entry.digest())
                ? "Catalog '%s' is up to date.".formatted(entry.name())
                : "Catalog '%s' updated.".formatted(entry.name()));
        console.info("OCI Artifact: %s".formatted(updated.ref()));
        console.info("Digest: %s".formatted(updated.digest()));
        return updated;
    }

    private CatalogEntry fetch(String catalogName, String catalogRef) throws IOException {
        Index index;
        try {
            index = registry.getIndex(ContainerRef.parse(catalogRef));
        }
        catch (OrasException ex) {
            // Without an HTTP status, the registry answered with something that is not an index (e.g. a template).
            if ((ex.getStatusCode() == null || ex.getStatusCode() <= 0) && !ArtifactRegistry.isConnectionFailure(ex)) {
                throw new CliException("Cannot read '%s' as a template catalog: %s".formatted(catalogRef, ex.getMessage()), ex);
            }
            throw ex;
        }
        boolean isCatalog = index.getArtifactType() != null
                && ProjectMediaTypes.PROJECT_CATALOG_ARTIFACT_TYPE.equals(index.getArtifactType().getMediaType());
        if (!isCatalog) {
            throw new CliException("'%s' is not a template catalog published with 'arconia template catalog push'.".formatted(catalogRef));
        }
        ProjectCatalogCache.save(catalogName, index);
        console.verbose("Catalog '%s' saved to %s".formatted(catalogName, ProjectCatalogCache.resolveCacheFileForCatalog(catalogName)));
        return new CatalogEntry(catalogName, catalogRef, index.getDescriptor().getDigest(), Instant.now());
    }

    private void print(CatalogEntry entry) throws IOException {
        Index index = ProjectCatalogCache.load(entry.name());
        if (index == null) {
            throw new CliException("No local copy of catalog '%s'. Run 'arconia template catalog update --name %s' to fetch it."
                    .formatted(entry.name(), entry.name()));
        }

        console.info("%s (%s)".formatted(entry.name(), entry.ref()));
        String description = index.getAnnotations() != null ? index.getAnnotations().get(ArtifactAnnotations.OCI_DESCRIPTION) : null;
        if (StringUtils.hasText(description)) {
            console.info("   %s".formatted(description));
        }
        console.newLine();
        console.table(TEMPLATE_TABLE_HEADERS, ProjectCatalogCache.templates(index).stream()
                .map(template -> List.of(template.name(), template.description(), template.type(), String.join(", ", template.labels())))
                .toList(), 3);
    }

    private static CatalogEntry require(ProjectCatalogRegistry catalogs, String catalogName) {
        CatalogEntry entry = catalogs.find(catalogName);
        if (entry == null) {
            throw new CliException("Catalog '%s' is not registered. Run 'arconia template catalog add' to register it first.".formatted(catalogName));
        }
        return entry;
    }

}
