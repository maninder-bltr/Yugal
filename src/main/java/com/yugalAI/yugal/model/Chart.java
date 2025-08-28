package com.yugalAI.yugal.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Setter
@AllArgsConstructor
public final class Chart {
    public final Map<String, Double> planetLongitudes;
    @Getter
    public final double ascendant;
    private final double[] houseCusps;

    public double getPlanet(String key) {
        return planetLongitudes.getOrDefault(key, Double.NaN);
    }

    public double getHouseCusp(int house) {
        if (house < 1 || house > 12) throw new IllegalArgumentException("House must be 1–12");
        return houseCusps[house];
    }

    public double[] getAllCusps() {
        return houseCusps.clone();
    }
}
