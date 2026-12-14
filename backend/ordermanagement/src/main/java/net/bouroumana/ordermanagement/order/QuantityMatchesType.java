package net.bouroumana.ordermanagement.order;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * BR-04 on a request body: a PRODUCT needs a quantity of at least 1, a SERVICE has none.
 * A class-level constraint, because the rule involves two fields. The error is reported on
 * the "quantity" field, so the frontend can show it under the right input.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = QuantityMatchesType.Validator.class)
public @interface QuantityMatchesType {

    String message() default "Quantity doesn't match the order type.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** A request body that has a type and a quantity. */
    interface Checked {
        OrderType type();

        Integer quantity();
    }

    class Validator implements ConstraintValidator<QuantityMatchesType, Checked> {

        @Override
        public boolean isValid(Checked body, ConstraintValidatorContext context) {
            String problem = problem(body.type(), body.quantity());
            if (problem == null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(problem)
                    .addPropertyNode("quantity")
                    .addConstraintViolation();
            return false;
        }

        /**
         * The rule itself, also used when editing (the type comes from the database there).
         * Returns the message to show, or null if the quantity is right. A missing type is
         * reported by @NotNull on the type, not here. (It lives in this class because an
         * annotation type can't contain methods with a body.)
         */
        public static String problem(OrderType type, Integer quantity) {
            if (type == OrderType.PRODUCT && quantity == null) {
                return "Quantity is required for a product.";
            }
            if (type == OrderType.PRODUCT && quantity < 1) {
                return "Quantity must be at least 1.";
            }
            if (type == OrderType.SERVICE && quantity != null) {
                return "A service has no quantity.";
            }
            return null;
        }
    }
}
