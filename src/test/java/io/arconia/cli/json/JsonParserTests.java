package io.arconia.cli.json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.arconia.cli.core.CliException;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JsonParser}.
 */
class JsonParserTests {

    record Person(String firstName, String lastName) {}

    @Test
    void toJsonSerializesRecord() {
        String json = JsonParser.toJson(new Person("John", "Doe"));
        assertThat(json).isEqualTo("""
                {"firstName":"John","lastName":"Doe"}""");
    }

    @Test
    void toJsonSerializesNullFieldAsNull() {
        String json = JsonParser.toJson(new Person("John", null));
        assertThat(json).isEqualTo("""
                {"firstName":"John","lastName":null}""");
    }

    @Test
    void toBytesMatchesToJsonBytes() {
        Person person = new Person("John", "Doe");
        assertThat(JsonParser.toBytes(person)).isEqualTo(JsonParser.toJson(person).getBytes());
    }

    @Test
    void fromJsonDeserializesRecord() {
        Person person = JsonParser.fromJson("""
                {
                    "firstName": "John",
                    "lastName": "Doe"
                }""", Person.class);
        assertThat(person.firstName()).isEqualTo("John");
        assertThat(person.lastName()).isEqualTo("Doe");
    }

    @Test
    void fromJsonIgnoresUnknownFields() {
        Person person = JsonParser.fromJson("""
                {
                    "firstName": "John",
                    "lastName": "Doe",
                    "unknown": "value"
                }""", Person.class);
        assertThat(person.firstName()).isEqualTo("John");
    }

    @Test
    void toJsonPrettyPrintIsIndented() {
        String json = JsonParser.toJsonPrettyPrint(new Person("John", "Doe"));
        assertThat(json).isEqualTo("""
                {
                  "firstName" : "John",
                  "lastName" : "Doe"
                }""");
    }

    @Test
    void roundTripPreservesData() {
        Person original = new Person("John", "Doe");
        Person roundTripped = JsonParser.fromJson(JsonParser.toJson(original), Person.class);
        assertThat(roundTripped).isEqualTo(original);
    }

    @Test
    void fromJsonFileParsesValidFile(@TempDir Path directory) throws IOException {
        Path file = Files.writeString(directory.resolve("data.json"), "{\"name\": \"demo\"}");

        assertThat(JsonParser.fromJsonFile(file, java.util.Map.class)).containsEntry("name", "demo");
    }

    @Test
    void whenFileIsNotValidJsonThenErrorNamesTheFile(@TempDir Path directory) throws IOException {
        Path file = Files.writeString(directory.resolve("data.json"), "{ broken");

        assertThatThrownBy(() -> JsonParser.fromJsonFile(file, java.util.Map.class))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("data.json' is not valid")
                .hasCauseInstanceOf(tools.jackson.core.JacksonException.class);
    }

    @Test
    void whenFileDoesNotExistThenErrorSaysSo(@TempDir Path directory) {
        assertThatThrownBy(() -> JsonParser.fromJsonFile(directory.resolve("missing.json"), java.util.Map.class))
                .isInstanceOf(CliException.class)
                .hasMessageContaining("File not found")
                .hasMessageContaining("missing.json");
    }

}
