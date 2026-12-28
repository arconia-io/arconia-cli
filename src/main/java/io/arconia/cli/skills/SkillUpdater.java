package io.arconia.cli.skills;

import java.util.Optional;

import org.springframework.util.Assert;

import land.oras.ContainerRef;
import land.oras.Registry;

import io.arconia.cli.utils.SemverUtils;

/**
 * Finds out whether an installed skill has an update.
 * <p>
 * A skill installed with a version moves to the newest stable version of its repository, never to
 * an older version or a pre-release. A skill installed with another tag (e.g. {@code latest})
 * follows that tag: it has an update when the tag points to something else than what is installed.
 */
public final class SkillUpdater {

    private final Registry registry;

    public SkillUpdater(Registry registry) {
        Assert.notNull(registry, "registry cannot be null");
        this.registry = registry;
    }

    public sealed interface UpdateCheckResult {

        record UpToDate(String name, String tag) implements UpdateCheckResult {}

        record UpdateAvailable(String name, String currentTag, String newestTag, String newestRef) implements UpdateCheckResult {}

    }

    public UpdateCheckResult checkForUpdate(SkillsLockfile.LockfileEntry entry) {
        Assert.notNull(entry, "entry cannot be null");

        SkillsLockfile.Source source = entry.source();
        ContainerRef installedRef = ContainerRef.parse("%s:%s".formatted(source.repositoryRef(), source.tag()));

        Optional<String> newerVersion = SemverUtils.findNewerVersion(source.tag(), registry.getTags(installedRef).tags());
        if (newerVersion.isPresent()) {
            return new UpdateCheckResult.UpdateAvailable(entry.name(), source.tag(), newerVersion.get(),
                    "%s:%s".formatted(source.repositoryRef(), newerVersion.get()));
        }
        if (registry.getManifest(installedRef).getDigest().equals(source.digest())) {
            return new UpdateCheckResult.UpToDate(entry.name(), source.tag());
        }
        return new UpdateCheckResult.UpdateAvailable(entry.name(), source.tag(), source.tag(), installedRef.toString());
    }

}
