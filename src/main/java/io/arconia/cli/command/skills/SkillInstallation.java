package io.arconia.cli.command.skills;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import io.arconia.cli.core.CliConsole;
import io.arconia.cli.core.CliException;
import io.arconia.cli.skills.SkillInstaller;
import io.arconia.cli.skills.SkillRef;
import io.arconia.cli.skills.SkillsManifest;

/**
 * Installs a skill and reports the outcome. Shared by the commands installing skills.
 */
final class SkillInstallation {

    private SkillInstallation() {}

    static void installByRef(String ref, SkillInstaller installer, Path projectRoot, List<String> additionalBasePaths, CliConsole console) {
        try {
            console.info("Resolving skill: %s".formatted(ref));

            SkillRef skillRef = SkillRef.parse(ref);
            SkillInstaller.InstallResult result = installer.install(skillRef, projectRoot, additionalBasePaths);

            console.info("Installed skill '%s' in %s".formatted(result.skillName(), result.installPath()));
            if (!additionalBasePaths.isEmpty()) {
                console.info("  Also linked from: %s".formatted(String.join(", ", additionalBasePaths)));
            }
            console.verbose("Digest: %s".formatted(result.ref().digest()));
        }
        catch (IOException ex) {
            throw new CliException("Failed to install skill '%s': %s".formatted(ref, ex.getMessage()), ex);
        }
        catch (IllegalArgumentException ex) {
            throw new CliException("Invalid skill reference '%s': %s".formatted(ref, ex.getMessage()), ex);
        }
    }

    static void installDeclared(SkillsManifest.SkillEntry entry, SkillInstaller installer, Path projectRoot, CliConsole console) {
        String reference = entry.version() != null ? "%s:%s".formatted(entry.source(), entry.version()) : entry.source();
        try {
            console.info("Resolving skill: %s".formatted(reference));

            SkillInstaller.InstallResult result = installer.installDeclared(entry, projectRoot);

            console.info("Installed skill '%s' in %s".formatted(result.skillName(), result.installPath()));
            console.verbose("Digest: %s".formatted(result.ref().digest()));
        }
        catch (IOException ex) {
            throw new CliException("Failed to install skill '%s': %s".formatted(reference, ex.getMessage()), ex);
        }
        catch (IllegalArgumentException ex) {
            throw new CliException("Invalid skill '%s' in %s: %s".formatted(entry.name(), SkillsManifest.FILENAME, ex.getMessage()), ex);
        }
    }

}
