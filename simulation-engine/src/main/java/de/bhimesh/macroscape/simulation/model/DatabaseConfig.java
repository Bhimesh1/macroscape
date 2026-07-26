package de.bhimesh.macroscape.simulation.model;

public record DatabaseConfig(
        long queryProcessingTimeMillis,
        int maxConcurrentQueries,
        int queueCapacity
) {

    public DatabaseConfig {
        InputValidation.inclusive(
                queryProcessingTimeMillis, 0, 600_000,
                "database.queryProcessingTimeMillis"
        );
        InputValidation.inclusive(
                maxConcurrentQueries, 1, 100_000,
                "database.maxConcurrentQueries"
        );
        InputValidation.inclusive(
                queueCapacity, 0, 1_000_000, "database.queueCapacity"
        );
    }
}