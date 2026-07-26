package de.bhimesh.macroscape.simulation.model;

public record TrafficConfig(
        int requestsPerSecond,
        int durationSeconds,
        long requestTimeoutMillis
) {

    public TrafficConfig {
        InputValidation.inclusive(
                requestsPerSecond, 1, 100_000, "traffic.requestsPerSecond"
        );
        InputValidation.inclusive(
                durationSeconds, 1, 3_600, "traffic.durationSeconds"
        );
        InputValidation.inclusive(
                requestTimeoutMillis, 1, 3_600_000,
                "traffic.requestTimeoutMillis"
        );
    }
}