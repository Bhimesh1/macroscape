package de.bhimesh.macroscape.simulation.model;

public record ServiceConfig(
        int instanceCount,
        long processingTimeMillis,
        int concurrencyPerInstance,
        int queueCapacity
) {

    public ServiceConfig {
        InputValidation.inclusive(
                instanceCount, 1, 10_000, "service.instanceCount"
        );
        InputValidation.inclusive(
                processingTimeMillis, 0, 600_000,
                "service.processingTimeMillis"
        );
        InputValidation.inclusive(
                concurrencyPerInstance, 1, 10_000,
                "service.concurrencyPerInstance"
        );
        InputValidation.inclusive(
                queueCapacity, 0, 1_000_000, "service.queueCapacity"
        );
    }
}