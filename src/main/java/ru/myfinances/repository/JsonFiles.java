package ru.myfinances.repository;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class JsonFiles {

    private static final ObjectMapper MAPPER = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(SerializationFeature.INDENT_OUTPUT)
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private JsonFiles() {
    }

    static <T> T read(Path file, Class<T> type) throws IOException {
        try (var input = Files.newInputStream(file)) {
            T result = MAPPER.readValue(input, type);
            if (result == null) {
                throw new IOException("Пустой снимок JSON.");
            }
            return result;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IOException("Некорректные данные в JSON: " + file.getFileName(), e);
        }
    }

    static byte[] encode(Object value) throws IOException {
        return MAPPER.writeValueAsBytes(value);
    }
}
