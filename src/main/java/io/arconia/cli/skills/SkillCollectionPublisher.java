package io.arconia.cli.skills;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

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
import io.arconia.cli.skills.ArtifactPublishReport.ArtifactEntry;
import io.arconia.cli.utils.DateTimeUtils;
import io.arconia.cli.utils.GitUtils;
import io.arconia.cli.utils.OciUtils;

/**
 * Publishes a collection of agent skills as an OCI index, following the Agent Skills OCI Artifacts Specification.
 */
public final class SkillCollectionPublisher {

    private static final String DEFAULT_DESCRIPTION = "Agent Skills Collection";

    private final Registry registry;
    private final CliConsole console;

    public SkillCollectionPublisher(Registry registry, CliConsole console) {
        Assert.notNull(registry, "registry cannot be null");
        Assert.notNull(console, "console cannot be null");
        this.registry = registry;
        this.console = console;
    }

    /**
     * Publishes a collection listing the skills of a publish report, the skills given by reference, or both.
     * Every skill is looked up in the registry, so the collection records what is actually published.
     */
    public ArtifactPublishReport publish(SkillCollectionPushArguments arguments) throws IOException {
        Assert.notNull(arguments, "arguments cannot be null");

        // The reference of each skill to include. Skills from a report are looked up by their digest.
        List<String> skillRefs = new ArrayList<>();
        List<String> lookupRefs = new ArrayList<>();
        if (arguments.fromReport() != null) {
            for (ArtifactEntry skill : ArtifactPublishReport.load(arguments.fromReport()).artifacts()) {
                skillRefs.add(skill.ref());
                lookupRefs.add(skill.pinnedRef());
            }
            console.info("Loaded %d skill(s) from %s".formatted(skillRefs.size(), arguments.fromReport()));
        }
        for (String skillRef : arguments.skills()) {
            if (!skillRefs.contains(skillRef)) {
                skillRefs.add(skillRef);
                lookupRefs.add(skillRef);
            }
        }
        if (skillRefs.isEmpty()) {
            throw new CliException("There is no skill to publish in the collection.");
        }

        console.info("Publishing collection '%s' with %d skill(s)...".formatted(arguments.name(), skillRefs.size()));

        // A skill is found in a collection by its name: each name can be there once.
        List<ManifestDescriptor> descriptors = new ArrayList<>();
        Map<String, String> refsByName = new HashMap<>();
        for (int i = 0; i < skillRefs.size(); i++) {
            ManifestDescriptor descriptor = describe(skillRefs.get(i), lookupRefs.get(i));
            String skillName = descriptor.getAnnotations().get(SkillAnnotations.SKILL_NAME);
            String other = refsByName.put(skillName, skillRefs.get(i));
            if (other != null) {
                throw new CliException("Two skills are named '%s': %s and %s. A collection can list each name once."
                        .formatted(skillName, other, skillRefs.get(i)));
            }
            descriptors.add(descriptor);
        }

        // An OCI index has no config: the collection is described by the annotations of the index and of its entries.
        ContainerRef collectionRef = arguments.ref();
        Index index = Index.fromManifests(descriptors)
                .withArtifactType(ArtifactType.from(SkillMediaTypes.COLLECTION_ARTIFACT_TYPE))
                .withAnnotations(buildCollectionAnnotations(arguments));
        String digest = registry.pushIndex(collectionRef, index).getDescriptor().getDigest();

        console.info("Published collection '%s'".formatted(arguments.name()));
        console.info("OCI Artifact: %s".formatted(collectionRef));
        for (String additionalTag : arguments.additionalTags()) {
            // The index as it was built, not as the registry returned it, so that the digest stays the same.
            ContainerRef taggedRef = collectionRef.withTag(additionalTag);
            registry.pushIndex(taggedRef, index);
            console.info("Tagged: %s".formatted(taggedRef));
        }
        console.info("Digest: %s".formatted(digest));

        ArtifactPublishReport report = ArtifactPublishReport.of(List.of(new ArtifactEntry(
                arguments.name(), collectionRef.toString(), collectionRef.getTag(), digest, arguments.description())));
        if (arguments.reportPath() != null) {
            report.save(arguments.reportPath());
            console.info("Report: %s".formatted(arguments.reportPath()));
        }
        return report;
    }

    private ManifestDescriptor describe(String skillRef, String lookupRef) {
        console.verbose("Looking up skill '%s'...".formatted(lookupRef));

        Manifest manifest;
        try {
            manifest = registry.getManifest(ContainerRef.parse(lookupRef));
        }
        catch (OrasException ex) {
            // Without an HTTP status, the registry answered with something that is not a manifest (e.g. an index).
            if ((ex.getStatusCode() == null || ex.getStatusCode() <= 0) && !ArtifactRegistry.isConnectionFailure(ex)) {
                throw new CliException("'%s' is not an agent skill published with 'arconia skills push'.".formatted(skillRef), ex);
            }
            throw ex;
        }
        if (!SkillMediaTypes.SKILL_ARTIFACT_TYPE.equals(manifest.getArtifactTypeAsString())) {
            throw new CliException("'%s' is not an agent skill published with 'arconia skills push'.".formatted(skillRef));
        }
        ManifestDescriptor descriptor = manifest.getDescriptor();
        Map<String, String> skillAnnotations = manifest.getAnnotations() != null ? manifest.getAnnotations() : Map.of();
        String repository = OciUtils.extractRepoBase(skillRef);
        String name = skillAnnotations.getOrDefault(SkillAnnotations.SKILL_NAME, repository.substring(repository.lastIndexOf('/') + 1));
        String version = skillAnnotations.getOrDefault(ArtifactAnnotations.OCI_VERSION, OciUtils.extractTag(skillRef));

        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(SkillAnnotations.SKILL_NAME, name);
        annotations.put(ArtifactAnnotations.OCI_TITLE, name);
        if (StringUtils.hasText(version)) {
            annotations.put(ArtifactAnnotations.OCI_VERSION, version);
        }
        annotations.put(SkillAnnotations.SKILL_REF, skillRef);
        if (StringUtils.hasText(skillAnnotations.get(ArtifactAnnotations.OCI_DESCRIPTION))) {
            annotations.put(ArtifactAnnotations.OCI_DESCRIPTION, skillAnnotations.get(ArtifactAnnotations.OCI_DESCRIPTION));
        }
        return ManifestDescriptor.of(ArtifactMediaTypes.IMAGE_MANIFEST, descriptor.getDigest(), descriptor.getSize())
                .withArtifactType(SkillMediaTypes.SKILL_ARTIFACT_TYPE)
                .withAnnotations(annotations);
    }

    private static Map<String, String> buildCollectionAnnotations(SkillCollectionPushArguments arguments) {
        Map<String, String> annotations = new LinkedHashMap<>();
        annotations.put(ArtifactAnnotations.OCI_CREATED, DateTimeUtils.nowIso());
        annotations.put(ArtifactAnnotations.OCI_TITLE, arguments.name());
        annotations.put(ArtifactAnnotations.OCI_DESCRIPTION,
                StringUtils.hasText(arguments.description()) ? arguments.description() : DEFAULT_DESCRIPTION);
        annotations.put(ArtifactAnnotations.OCI_VERSION, arguments.ref().getTag());
        // The source and revision come from the Git repository of the current directory, when there is one.
        String remoteUrl = GitUtils.getRemoteUrl(null);
        if (StringUtils.hasText(remoteUrl)) {
            annotations.put(ArtifactAnnotations.OCI_SOURCE, remoteUrl);
        }
        String revision = GitUtils.getRevision(null);
        if (StringUtils.hasText(revision)) {
            annotations.put(ArtifactAnnotations.OCI_REVISION, revision);
        }
        annotations.put(SkillAnnotations.COLLECTION_NAME, arguments.name());
        // Annotations given by the user take precedence.
        annotations.putAll(arguments.annotations());
        return annotations;
    }

}
