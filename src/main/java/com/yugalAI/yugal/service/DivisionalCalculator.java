package com.yugalAI.yugal.service;

import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.utils.AstroUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public final class DivisionalCalculator {
    public Map<String, String> computeDivisions(Chart chart) {
        Map<String, String> result = new HashMap<>();
        for (var entry : chart.planetLongitudes.entrySet()) {
            String planet = entry.getKey();
            double lon = entry.getValue();
            result.put(planet + "_D1", formatSignDeg(lon));
            result.put(planet + "_D9", formatSignDeg(computeD9(lon)));
            result.put(planet + "_D10", formatSignDeg(computeD10(lon)));
        }
        return result;
    }

    private static double computeD9(double lon) {
        // navamsa: each sign split into 9 parts (3.333...°)
        double normalized = AstroUtils.normalize(lon);
        int sign = (int)Math.floor(normalized / 30.0);
        double degInSign = normalized % 30.0;
        int part = (int)Math.floor(degInSign / (30.0/9.0)); // 0..8
        // navamsa sign start rule (simple canonical mapping: start sign = sign + part, mod 12)
        int navSign = (sign + part) % 12;
        double remDeg = (degInSign % (30.0/9.0)) * 9; // approximate degree inside navamsa
        return navSign * 30.0 + remDeg;
    }

    private static double computeD10(double lon) {
        double normalized = AstroUtils.normalize(lon);
        int sign = (int)Math.floor(normalized / 30.0);
        double degInSign = normalized % 30.0;
        int part = (int)Math.floor(degInSign / 3.0); // 0..9
        int dasSign = (sign + part) % 12;
        double remDeg = (degInSign % 3.0) * 10.0; // approximate
        return dasSign * 30.0 + remDeg;
    }

    private static String formatSignDeg(double lon) {
        int rashi = AstroUtils.rashiIndex(lon);
        double degInSign = AstroUtils.degInSign(lon);
        return AstroUtils.rashiName(rashi) + " " + String.format("%.2f°", degInSign);
    }
}
