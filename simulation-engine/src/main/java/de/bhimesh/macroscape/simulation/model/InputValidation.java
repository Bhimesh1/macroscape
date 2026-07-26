package de.bhimesh.macroscape.simulation.model;

final class InputValidation {

    private InputValidation() {
    }

    static int inclusive(int value, int minimum, int maximum, String field) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum
            );
        }
        return value;
    }

    static long inclusive(long value, long minimum, long maximum, String field) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum
            );
        }
        return value;
    }

    static <T> T required(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    static long productWithinLimit(
            String field,
            long left,
            long right,
            long maximum
    ) {
        final long result;

        try {
            result = Math.multiplyExact(left, right);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(field + " overflowed", exception);
        }

        if (result > maximum) {
            throw new IllegalArgumentException(
                    field + " must not exceed " + maximum
            );
        }

        return result;
    }
}