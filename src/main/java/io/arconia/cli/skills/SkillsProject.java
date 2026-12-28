package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Path;

import org.springframework.util.Assert;

/**
 * The skills of a project: what it declares ({@link SkillsManifest}) and what is installed
 * ({@link SkillsLockfile}). Both files are read once, changed in memory, and written by {@link #save()}
 * only when they changed, so that a file is never rewritten, reformatted or created for nothing.
 */
public final class SkillsProject {

    private final Path root;

    private SkillsManifest manifest;
    private SkillsManifest savedManifest;

    private SkillsLockfile lockfile;
    private SkillsLockfile savedLockfile;

    private SkillsProject(Path root, SkillsManifest manifest, SkillsLockfile lockfile) {
        this.root = root;
        this.manifest = this.savedManifest = manifest;
        this.lockfile = this.savedLockfile = lockfile;
    }

    public static SkillsProject load(Path projectRoot) throws IOException {
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        Path root = projectRoot.toAbsolutePath().normalize();
        return new SkillsProject(root, SkillsManifest.load(root), SkillsLockfile.load(root));
    }

    public Path root() {
        return root;
    }

    public SkillsManifest manifest() {
        return manifest;
    }

    public SkillsLockfile lockfile() {
        return lockfile;
    }

    /**
     * Declares the skill in the manifest, unless it is already declared exactly like that.
     */
    public void declare(SkillsManifest.SkillEntry entry) {
        if (!entry.equals(manifest.find(entry.name()))) {
            manifest = manifest.with(entry);
        }
    }

    /**
     * Records the installed skill in the lockfile.
     */
    public void lock(SkillsLockfile.LockfileEntry entry) {
        lockfile = lockfile.with(entry);
    }

    /**
     * Removes the skill from the manifest and the lockfile.
     */
    public void remove(String skillName) {
        if (manifest.find(skillName) != null) {
            manifest = manifest.without(skillName);
        }
        if (lockfile.find(skillName) != null) {
            lockfile = lockfile.without(skillName);
        }
    }

    /**
     * Writes the manifest and the lockfile, each only if it changed since it was read or last written.
     */
    public void save() throws IOException {
        if (manifest != savedManifest) {
            manifest.save(root);
            savedManifest = manifest;
        }
        if (lockfile != savedLockfile) {
            lockfile.save(root);
            savedLockfile = lockfile;
        }
    }

}
