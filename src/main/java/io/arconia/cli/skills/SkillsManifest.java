package io.arconia.cli.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import io.arconia.cli.json.JsonParser;
import io.arconia.cli.utils.IoUtils;

/**
 * The skills a project declares, stored in {@code skills.json} at the root of the project
 * and meant to be committed. It says which skills the project wants; the {@link SkillsLockfile}
 * says exactly what was installed.
 * <p>
 * A manifest is immutable: changes return a new one.
 *
 * @param skills the declared skills
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SkillsManifest(List<SkillEntry> skills) {

    public static final String FILENAME = "skills.json";

    public SkillsManifest {
        skills = skills != null ? List.copyOf(skills) : List.of();
    }

    /**
     * A declared skill.
     *
     * @param name the name of the skill
     * @param source the registry and repository the skill comes from
     * @param version the version tag; {@code latest} when missing
     * @param additionalBasePaths the directories of other agent vendors the skill is also linked from
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SkillEntry(
            String name,
            String source,
            @Nullable String version,
            @Nullable List<String> additionalBasePaths
    ) {

        public SkillEntry {
            Assert.hasText(name, "name cannot be null or empty");
            Assert.hasText(source, "source cannot be null or empty");
            additionalBasePaths = additionalBasePaths == null || additionalBasePaths.isEmpty() ? null : List.copyOf(additionalBasePaths);
        }

        /**
         * Returns the reference the entry declares.
         *
         * @throws IllegalArgumentException if the source or version is not valid
         */
        public SkillRef toRef() {
            return SkillRef.parse(version != null ? "%s:%s".formatted(source, version) : source);
        }

    }

    /**
     * Loads the manifest of the given project, which is empty if the project has none.
     */
    public static SkillsManifest load(Path projectRoot) throws IOException {
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        Path manifestPath = projectRoot.resolve(FILENAME);
        if (!Files.exists(manifestPath)) {
            return new SkillsManifest(List.of());
        }
        return JsonParser.fromJsonFile(manifestPath, SkillsManifest.class);
    }

    public void save(Path projectRoot) throws IOException {
        Assert.notNull(projectRoot, "projectRoot cannot be null");
        IoUtils.writeAtomically(projectRoot.resolve(FILENAME), JsonParser.toJsonPrettyPrint(this) + "\n");
    }

    @Nullable
    public SkillEntry find(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return skills.stream().filter(skill -> skill.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * Returns a manifest with the given skill, replacing in place the one declared with the same name.
     */
    public SkillsManifest with(SkillEntry entry) {
        Assert.notNull(entry, "entry cannot be null");
        List<SkillEntry> updated = new ArrayList<>(skills);
        int position = updated.indexOf(find(entry.name()));
        if (position >= 0) {
            updated.set(position, entry);
        }
        else {
            updated.add(entry);
        }
        return new SkillsManifest(updated);
    }

    /**
     * Returns a manifest without the skill declared with the given name.
     */
    public SkillsManifest without(String name) {
        Assert.hasText(name, "name cannot be null or empty");
        return new SkillsManifest(skills.stream().filter(skill -> !skill.name().equals(name)).toList());
    }

}
