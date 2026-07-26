package de.bhimesh.macroscape.simulation.model;

public record SimulationInput(
        TrafficConfig traffic,
        LoadBalancerConfig loadBalancer,
        ServiceConfig service,
        DatabaseConfig database
) {

    public SimulationInput {
        traffic = InputValidation.required(traffic, "traffic");
        loadBalancer = InputValidation.required(loadBalancer, "loadBalancer");
        service = InputValidation.required(service, "service");
        database = InputValidation.required(database, "database");

        InputValidation.productWithinLimit(
                "generatedRequestCount",
                traffic.requestsPerSecond(),
                traffic.durationSeconds(),
                1_000_000
        );

        InputValidation.productWithinLimit(
                "serviceSlotCount",
                service.instanceCount(),
                service.concurrencyPerInstance(),
                100_000
        );
    }

    public long generatedRequestCount() {
        return Math.multiplyExact(
                (long) traffic.requestsPerSecond(),
                traffic.durationSeconds()
        );
    }

    public long serviceSlotCount() {
        return Math.multiplyExact(
                (long) service.instanceCount(),
                service.concurrencyPerInstance()
        );
    }

    public long databaseSlotCount() {
        return database.maxConcurrentQueries();
    }
}