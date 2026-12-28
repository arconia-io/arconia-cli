package io.arconia.cli.project.catalog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.util.Assert;

import land.oras.ArtifactType;
import land.oras.ContainerRef;
import land.oras.Index;
import land.oras.Manifest;
import land.oras.ManifestDescriptor;
import land.oras.Registry;
import land.oras.exception.OrasException;

import io.arconia.cli.artifact.ArtifactAnnotations;
import io.arconia.cli.artifact.ArtifactMediaTypes;
import io.arconia.cli.artifact.ArtifactRegistry;
import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.project.ProjectPushReport;
import io.arconia.cli.project.ProjectTemplate;
import io.arconia.cli.project.catalog.oci.ProjectCatalogAnnotations;
import io.arconia.cli.project.oci.ProjectMediaTypes;
import io.arconia.cli.utils.IoUtils;

/**
 * Publishes a catalog of project templates as an OCI index.
 */
public final class ProjectCatalogPublisher {

    private final Registry registry;
    private final CliConsole console;

    public ProjectCatalogPublisher(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Publishes a catalog listing the templates of a push report, the templates given by reference, or both.
     * Every template is looked up in the registry, so the catalog records what is actually published.
     */
    public ProjectCatalogPushReport publish(ProjectCatalogPushArguments arguments) throws IOException {
        Assert.notNull(arguments, "arguments cannot be null");

        // The reference of each template to include. Templates from a report are looked up by their digest.
        List<String> templateRefs = new ArrayList<>();
        List<String> lookupRefs = new ArrayList<>();
        if (arguments.fromReport() != null) {
            for (ProjectTemplate template : ProjectPushReport.load(arguments.fromReport()).artifacts()) {
                templateRefs.add(template.ref());
                lookupRefs.add(template.pinnedRef());
            }
            console.info("Loaded %d template(s) from %s".formatted(templateRefs.size(), arguments.fromReport()));
        }
        for (String templateRef : arguments.templates()) {
            if (!templateRefs.contains(templateRef)) {
                templateRefs.add(templateRef);
                lookupRefs.add(templateRef);
            }
        }
        if (templateRefs.isEmpty()) {
            throw new CliException("There is no template to publish in the catalog.");
        }

        console.info("Publishing catalog '%s' with %d template(s)...".formatted(arguments.name(), templateRefs.size()));

        // A template is found in a catalog by its name: each name can be there once.
        List<ManifestDescriptor> descriptors = new ArrayList<>();
        Map<String, String> refsByName = new HashMap<>();
        for (int i = 0; i < templateRefs.size(); i++) {
            ManifestDescriptor descriptor = describe(templateRefs.get(i), lookupRefs.get(i));
            String other = refsByName.put(descriptor.getAnnotations().get(ArtifactAnnotations.OCI_TITLE), templateRefs.get(i));
            if (other != null) {
                throw new CliException("Two templates are named '%s': %s and %s. A catalog can list each name once."
                        .formatted(descriptor.getAnnotations().get(ArtifactAnnotations.OCI_TITLE), other, templateRefs.get(i)));
            }
            descriptors.add(descriptor);
        }

        ContainerRef catalogRef = arguments.ref();
        Index index = registry.pushIndex(catalogRef, Index.fromManifests(descriptors)
                .withArtifactType(ArtifactType.from(ProjectMediaTypes.PROJECT_CATALOG_ARTIFACT_TYPE))
                .withAnnotations(ProjectCatalogAnnotations.computeAnnotations(IoUtils.getProjectPath(), arguments)));
        String digest = index.getDescriptor().getDigest();

        console.info("Published catalog '%s'".formatted(arguments.name()));
        console.info("OCI Artifact: %s".formatted(catalogRef));
        console.info("Digest: %s".formatted(digest));

        var report = new ProjectCatalogPushReport(List.of(new ProjectCatalogPushReport.ArtifactEntry(
                arguments.name(), arguments.description(), catalogRef.toString(), catalogRef.getTag(), digest)));
        if (arguments.reportPath() != null) {
            report.save(arguments.reportPath());
            console.info("Report: %s".formatted(arguments.reportPath()));
        }
        return report;
    }

    private ManifestDescriptor describe(String templateRef, String lookupRef) {
        console.verbose("Looking up template '%s'...".formatted(lookupRef));

        Manifest manifest;
        try {
            manifest = registry.getManifest(ContainerRef.parse(lookupRef));
        }
        catch (OrasException ex) {
            // Without an HTTP status, the registry answered with something that is not a manifest (e.g. an index).
            if ((ex.getStatusCode() == null || ex.getStatusCode() <= 0) && !ArtifactRegistry.isConnectionFailure(ex)) {
                throw new CliException("'%s' is not a project template published with 'arconia template push'.".formatted(templateRef), ex);
            }
            throw ex;
        }
        ManifestDescriptor descriptor = manifest.getDescriptor();
        boolean isTemplate = manifest.getArtifactType() != null
                && ProjectMediaTypes.PROJECT_ARTIFACT_TYPE.equals(manifest.getArtifactType().getMediaType());
        ProjectTemplate template = isTemplate
                ? ProjectTemplate.fromAnnotations(manifest.getAnnotations(), templateRef, descriptor.getDigest())
                : null;
        if (template == null) {
            throw new CliException("'%s' is not a project template published with 'arconia template push'.".formatted(templateRef));
        }

        return ManifestDescriptor.of(ArtifactMediaTypes.IMAGE_MANIFEST, descriptor.getDigest(), descriptor.getSize())
                .withArtifactType(ProjectMediaTypes.PROJECT_ARTIFACT_TYPE)
                .withAnnotations(template.toCatalogAnnotations());
    }

}
