package de.bhimesh.macroscape.simulation.model;

public record LoadBalancerConfig(
        long processingLatencyMillis
) {

    public LoadBalancerConfig {
        InputValidation.inclusive(
                processingLatencyMillis, 0, 600_000,
                "loadBalancer.processingLatencyMillis"
        );
    }
}