package com.inventory.common.json;

import com.fasterxml.jackson.core.StreamWriteFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.common.error.InvalidValueException;
import java.io.IOException;
import java.io.UncheckedIOException;

/** The only place that depends on the JSON library's configuration. */
public final class Json {

    private final ObjectMapper mapper = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN)
            // Be strict: a misspelt field or "quantity": 1.5 must not be silently accepted.
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .build();

    public <T> T read(byte[] body, Class<T> type) {
        try {
            T value = mapper.readValue(body, type);
            if (value == null) {
                throw new DomainException(ErrorType.INVALID, "The request body must be a JSON object");
            }
            return value;
        } catch (UnrecognizedPropertyException e) {
            throw new InvalidValueException(path(e), "is not a known field");
        } catch (JsonMappingException e) {
            String path = path(e);
            if (path.isEmpty()) {
                throw new DomainException(ErrorType.INVALID, "The request body must be a JSON object", e);
            }
            throw new InvalidValueException(path, "has a value of the wrong type or format");
        } catch (IOException e) {
            throw new DomainException(ErrorType.INVALID, "The request body is not valid JSON", e);
        }
    }

    /**
     * Reads a reply from another of our services. Unknown fields are ignored, so that service
     * can gain fields without breaking this one.
     */
    public <T> T readReply(byte[] body, Class<T> type) {
        try {
            return mapper.readerFor(type)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                    .readValue(body);
        } catch (IOException e) {
            throw new UncheckedIOException("Unreadable reply, expected " + type.getSimpleName(), e);
        }
    }

    public byte[] write(Object value) {
        try {
            return mapper.writeValueAsBytes(value);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not serialise " + value.getClass().getName(), e);
        }
    }

    private static String path(JsonMappingException e) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference reference : e.getPath()) {
            if (reference.getFieldName() == null) {
                path.append('[').append(reference.getIndex()).append(']');
            } else {
                path.append(path.isEmpty() ? "" : ".").append(reference.getFieldName());
            }
        }
        return path.toString();
    }
}
