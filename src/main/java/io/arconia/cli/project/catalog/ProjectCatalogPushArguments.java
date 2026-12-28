package io.arconia.cli.project.catalog;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import land.oras.ContainerRef;

/**
 * What a template catalog is published with.
 *
 * @param ref the reference to publish the catalog to, including the tag
 * @param name the name of the catalog
 * @param description the description of the catalog
 * @param annotations additional annotations for the catalog
 * @param fromReport a template push report listing templates to include, if any
 * @param templates the references of further templates to include
 * @param reportPath where to write the push report, if wanted
 */
public record ProjectCatalogPushArguments(
        ContainerRef ref,
        String name,
        String description,
        Map<String, String> annotations,
        @Nullable Path fromReport,
        List<String> templates,
        @Nullable Path reportPath
) {

    public ProjectCatalogPushArguments {
        Assert.notNull(ref, "ref cannot be null");
        Assert.hasText(name, "name cannot be null or empty");
        Assert.hasText(description, "description cannot be null or empty");
        annotations = annotations != null ? Map.copyOf(annotations) : Map.of();
        templates = templates != null ? List.copyOf(templates) : List.of();
    }

}
