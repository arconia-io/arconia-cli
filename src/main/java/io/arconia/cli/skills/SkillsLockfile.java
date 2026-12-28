package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.core.CliException;
import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * What is installed in a project, stored in {@code skills.lock.json} at the root of the project
 * and meant to be committed: for each skill, the exact artifact (by digest) and where its files are.
 * <p>
 * A lockfile is immutable: changes return a new one. Paths are relative to the project and use {@code /}.
 *
 * @param lockfileVersion the version of the file format
 * @param generatedAt when the lockfile was last changed
 * @param skills the installed skills
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SkillsLockfile(
        int lockfileVersion,
        String generatedAt,
        List<LockfileEntry> skills
) {

    public static final String FILENAME = "skills.lock.json";

    public static final int CURRENT_VERSION = 1;

    public SkillsLockfile {
        Assert.hasText(generatedAt, "generatedAt cannot be null or empty");
        skills = skills != null ? List.copyOf(skills) : List.of();
    }

    /**
     * An installed skill.
     *
     * @param name the name of the skill
     * @param path the directory holding the files of the skill
     * @param additionalPaths the links to that directory for other agent vendors
     * @param source the artifact the skill was installed from
     * @param installedAt when the skill was installed
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LockfileEntry(
            String name,
            String path,
            @Nullable List<String> additionalPaths,
            Source source,
            String installedAt
    ) {

        public LockfileEntry {
            Assert.hasText(name, "name cannot be null or empty");
            Assert.hasText(path, "path cannot be null or empty");
            Assert.notNull(source, "source cannot be null");
            Assert.hasText(installedAt, "installedAt cannot be null or empty");
            additionalPaths = additionalPaths == null || additionalPaths.isEmpty() ? null : List.copyOf(additionalPaths);
        }

        /**
         * Returns every path of the skill: its directory, then the links to it.
         */
        @JsonIgnore
        public List<String> allPaths() {
            List<String> all = new ArrayList<>();
            all.add(path);
            if (additionalPaths != null) {
                all.addAll(additionalPaths);
            }
            return all;
        }

    }

    /**
     * The artifact a skill was installed from.
     *
     * @param registry the registry host
     * @param repository the repository in the registry
     * @param tag the tag the skill was installed with
     * @param digest the digest of the installed artifact
     * @param ref the full reference, with tag and digest
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Source(
            String registry,
            String repository,
            String tag,
            String digest,
            String ref
    ) {

        private static final String DIGEST_PREFIX = "sha256:";

        public Source {
            Assert.hasText(registry, "registry cannot be null or empty");
            Assert.hasText(repository, "repository cannot be null or empty");
            Assert.hasText(tag, "tag cannot be null or empty");
            Assert.hasText(digest, "digest cannot be null or empty");
            if (!digest.startsWith(DIGEST_PREFIX)) {
                throw new IllegalArgumentException(
                        "Invalid digest format '%s'. Digest must start with '%s'.".formatted(digest, DIGEST_PREFIX));
            }
            Assert.hasText(ref, "ref cannot be null or empty");
        }

        /**
         * Creates the source for a reference whose digest is known.
         */
        public static Source of(SkillRef ref) {
            Assert.notNull(ref, "ref cannot be null");
            return new Source(ref.registry(), ref.repository(), ref.effectiveTag(), ref.digest(), ref.fullReference());
        }

        /**
         * Returns the registry and repository, without tag or digest.
         */
        @JsonIgnore
        public String repositoryRef() {
            return "%s/%s".formatted(registry, repository);
        }

    }

    public static SkillsLockfile empty() {
        return new SkillsLockfile(CURRENT_VERSION, Instant.now().toString(), List.of());
    }

    /**
     * Loads the lockfile of the given project, which is empty if the project has none.
     *
     * @throws CliException if the lockfile was written in a newer format than this CLI knows
     */
    public static SkillsLockfile load(Path projectRoot) throws IOException {
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        Path lockfilePath = projectRoot.resolve(FILENAME);
        if (!Files.exists(lockfilePath)) {
            return empty();
        }
        SkillsLockfile lockfile = JsonParser.fromJsonFile(lockfilePath, SkillsLockfile.class);
        if (lockfile.lockfileVersion() > CURRENT_VERSION) {
            throw new CliException("'%s' has format version %d, but this version of the Arconia CLI supports up to %d. Update the Arconia CLI."
                    .formatted(lockfilePath, lockfile.lockfileVersion(), CURRENT_VERSION));
        }
        return lockfile;
    }

    public void save(Path projectRoot) throws IOException {
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        IoUtils.writeAtomically(projectRoot.resolve(FILENAME), JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    @Nullable
    public LockfileEntry find(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return skills.stream().filter(skill -> skill.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * Returns a lockfile with the given skill, replacing in place the one installed with the same name.
     */
    public SkillsLockfile with(LockfileEntry entry) {
        Assert.notNull(entry, "entry cannot be null");
        List<LockfileEntry> updated = new ArrayList<>(skills);
        int position = updated.indexOf(find(entry.name()));
        if (position >= 0) {
            updated.set(position, entry);
        }
        else {
            updated.add(entry);
        }
        return new SkillsLockfile(CURRENT_VERSION, Instant.now().toString(), updated);
    }

    /**
     * Returns a lockfile without the skill installed with the given name.
     */
    public SkillsLockfile without(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return new SkillsLockfile(CURRENT_VERSION, Instant.now().toString(),
                skills.stream().filter(skill -> !skill.name().equals(name)).toList());
    }

}
