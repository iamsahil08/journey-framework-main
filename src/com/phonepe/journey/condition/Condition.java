package com.phonepe.journey.condition;

import com.phonepe.journey.model.Payload;

/** A rule that a payload either meets or doesn't. */
@FunctionalInterface
public interface Condition {
    boolean matches(Payload payload);

    default Condition and(Condition other) { return p -> matches(p) && other.matches(p); }
    default Condition or(Condition other) { return p -> matches(p) || other.matches(p); }

    static Condition event(String name) { return p -> p.event().equals(name); }

    static Condition attributeEquals(String key, String value) { return p -> value.equals(p.attributes().get(key)); }

    /** False when the attribute is missing or isn't a whole number. */
    static Condition attributeAtLeast(String key, long minimum) {
        return p -> {
            try {
                return Long.parseLong(p.attributes().getOrDefault(key, "")) >= minimum;
            } catch (NumberFormatException e) {
                return false;
            }
        };
    }
}