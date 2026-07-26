package de.bhimesh.macroscape.simulation.model;

public record SimulationProvenance(
        long architectureVersion,
        long scenarioVersion,
        String componentModelVersion,
        String engineVersion
) {

    public SimulationProvenance {
        componentModelVersion = InputValidation.required(
                componentModelVersion, "componentModelVersion"
        );
        engineVersion = InputValidation.required(
                engineVersion, "engineVersion"
        );
    }
}