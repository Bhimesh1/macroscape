package de.bhimesh.macroscape.simulation.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SimulationInputValidationTest {

    @Test
    void acceptsValidInputAndCalculatesDerivedCounts() {
        SimulationInput input = new SimulationInput(
                new TrafficConfig(3, 2, 1_000),
                new LoadBalancerConfig(10),
                new ServiceConfig(2, 20, 4, 10),
                new DatabaseConfig(30, 5, 10)
        );

        assertAll(
                () -> assertEquals(6, input.generatedRequestCount()),
                () -> assertEquals(8, input.serviceSlotCount()),
                () -> assertEquals(5, input.databaseSlotCount())
        );
    }

    @Test
    void acceptsExactCrossFieldLimits() {
        SimulationInput input = new SimulationInput(
                new TrafficConfig(100_000, 10, 1_000),
                new LoadBalancerConfig(0),
                new ServiceConfig(10_000, 0, 10, 0),
                new DatabaseConfig(0, 100_000, 0)
        );

        assertAll(
                () -> assertEquals(1_000_000, input.generatedRequestCount()),
                () -> assertEquals(100_000, input.serviceSlotCount())
        );
    }

    @Test
    void rejectsMissingConfigurationObjects() {
        TrafficConfig traffic = new TrafficConfig(1, 1, 1);
        LoadBalancerConfig loadBalancer = new LoadBalancerConfig(0);
        ServiceConfig service = new ServiceConfig(1, 0, 1, 0);
        DatabaseConfig database = new DatabaseConfig(0, 1, 0);

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationInput(
                                null, loadBalancer, service, database
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationInput(
                                traffic, null, service, database
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationInput(
                                traffic, loadBalancer, null, database
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationInput(
                                traffic, loadBalancer, service, null
                        )
                )
        );
    }

    @Test
    void rejectsTrafficValuesOutsideDeclaredRanges() {
        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(0, 1, 1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(100_001, 1, 1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(1, 0, 1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(1, 3_601, 1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(1, 1, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new TrafficConfig(1, 1, 3_600_001)
                )
        );
    }

    @Test
    void rejectsComponentValuesOutsideDeclaredRanges() {
        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new LoadBalancerConfig(-1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new LoadBalancerConfig(600_001)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServiceConfig(0, 0, 1, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServiceConfig(1, -1, 1, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServiceConfig(1, 0, 0, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new ServiceConfig(1, 0, 1, -1)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DatabaseConfig(-1, 1, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DatabaseConfig(0, 0, 0)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DatabaseConfig(0, 1, -1)
                )
        );
    }

    @Test
    void rejectsGeneratedRequestCountAboveLimit() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimulationInput(
                        new TrafficConfig(100_000, 11, 1_000),
                        new LoadBalancerConfig(0),
                        new ServiceConfig(1, 0, 1, 0),
                        new DatabaseConfig(0, 1, 0)
                )
        );
    }

    @Test
    void rejectsServiceSlotCountAboveLimit() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimulationInput(
                        new TrafficConfig(1, 1, 1_000),
                        new LoadBalancerConfig(0),
                        new ServiceConfig(10_000, 0, 11, 0),
                        new DatabaseConfig(0, 1, 0)
                )
        );
    }

    @Test
    void rejectsMissingProvenanceStrings() {
        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationProvenance(
                                1,
                                1,
                                null,
                                "0.1.0"
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new SimulationProvenance(
                                1,
                                1,
                                "fixed-four-stage-v1",
                                null
                        )
                )
        );
    }
}