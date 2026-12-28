package io.arconia.cli.artifact;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.util.Assert;
import org.springframework.util.FileSystemUtils;

import io.arconia.cli.utils.IoUtils;

import land.oras.LocalPath;
import land.oras.Manifest;
import land.oras.Registry;
import land.oras.utils.ArchiveUtils;
import land.oras.utils.SupportedCompression;

/**
 * Responsible for publishing OCI artifacts to an OCI registry.
 */
public class ArtifactPublisher {

    private final Registry registry;

    public ArtifactPublisher(Registry registry) {
        Assert.notNull(registry, "registry cannot be null");
        this.registry = registry;
    }

    /**
     * Publish an OCI artifact to the registry.
     * <p>
     * Only the files selected by {@link ArtifactContent} are published.
     */
    public Manifest publish(ArtifactInfo artifactInfo) throws IOException {
        Assert.notNull(artifactInfo, "artifactInfo cannot be null");

        Path stagingDirectory = IoUtils.createSystemTempDirectory("arconia-publish-");
        Path archive = null;
        try {
            Path content = ArtifactContent.stage(artifactInfo.path(), stagingDirectory);

            LocalPath contentLayer = ArchiveUtils.tarcompress(LocalPath.of(content, artifactInfo.contentType()),
                    SupportedCompression.GZIP.getMediaType());
            archive = contentLayer.getPath();
            contentLayer = LocalPath.of(archive, artifactInfo.contentType());

            return registry.pushArtifact(
                    artifactInfo.containerRef(),
                    artifactInfo.artifactType(),
                    artifactInfo.annotations(),
                    artifactInfo.config(),
                    contentLayer);
        }
        finally {
            if (archive != null) {
                Files.deleteIfExists(archive);
            }
            FileSystemUtils.deleteRecursively(stagingDirectory);
        }
    }

}
