package io.arconia.cli.json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import io.arconia.cli.core.CliException;

/**
 * Utility class for parsing and serializing JSON.
 */
public final class JsonParser {

    private static final JsonMapper jsonMapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.LOWER_CAMEL_CASE)
            .build();

    private JsonParser() {}

    public static byte[] toBytes(Object object) {
        return jsonMapper.writeValueAsBytes(object);
    }

    public static <T> T fromJson(String json, Class<T> type) {
        return jsonMapper.readValue(json, type);
    }

    /**
     * Reads and parses a JSON file written by the CLI or edited by the user.
     *
     * @throws CliException if the file does not exist or its content is not valid
     * @throws IOException if the file cannot be read
     */
    public static <T> T fromJsonFile(Path file, Class<T> type) throws IOException {
        String json;
        try {
            json = Files.readString(file);
        }
        catch (NoSuchFileException ex) {
            throw new CliException("File not found: %s".formatted(file), ex);
        }

        try {
            return jsonMapper.readValue(json, type);
        }
        catch (JacksonException ex) {
            throw new CliException("'%s' is not valid: %s".formatted(file, ex.getOriginalMessage()), ex);
        }
    }

    public static String toJson(Object object) {
        return jsonMapper.writeValueAsString(object);
    }

    public static String toJsonPrettyPrint(Object object) {
        return jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(object);
    }

}
