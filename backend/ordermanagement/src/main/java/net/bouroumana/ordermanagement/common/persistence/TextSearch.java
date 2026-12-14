package net.bouroumana.ordermanagement.common.persistence;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Locale;

/**
 * "Contains, ignoring case" for text filters (docs/api-contract.md, section 1.5).
 * The wildcards % and _ typed by the user are escaped: searching "50%" finds "50%", not everything.
 */
public final class TextSearch {

    private static final char ESCAPE = '\\';

    private TextSearch() {
    }

    public static Predicate contains(CriteriaBuilder cb, Expression<String> field, String text) {
        return cb.like(cb.lower(field), containsPattern(text), ESCAPE);
    }

    static String containsPattern(String text) {
        String escaped = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
