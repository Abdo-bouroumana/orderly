package net.bouroumana.ordermanagement.common.error;

import lombok.Getter;

import java.util.List;

/**
 * Invalid fields found by a service, when @Valid can't see the problem (the rule depends on
 * data in the database, such as an order's type). Answered exactly like a @Valid failure:
 * 400 VALIDATION_FAILED with one entry per field.
 */
@Getter
public class InvalidFieldsException extends RuntimeException {

    private final List<InvalidField> errors;

    public InvalidFieldsException(List<InvalidField> errors) {
        super("Some fields are invalid.");
        this.errors = List.copyOf(errors);
    }

    public static InvalidFieldsException of(String field, String message) {
        return new InvalidFieldsException(List.of(new InvalidField(field, message)));
    }
}
