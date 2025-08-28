package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.DataTables;
import com.yugalAI.yugal.dto.Mahadasha;
import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.utils.AstroUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Simple Vimshottari dasha helper.
 * - Determines current mahadasha lord based on Moon nakshatra index (0..26) and the canonical sequence.
 * - Computes approximate fraction used inside that mahadasha at birth (0..1).
 */
public final class VimshottariDasha {
    public final String startingLord;
    public final double fractionUsed; // 0..1 where 0 means start of mahadasha and 1 means end
    private static final String[] ORDER = DataTables.DASHA_ORDER;
    private static final int[] YEARS = DataTables.DASHA_YEARS;

    public VimshottariDasha(double moonLongitudeDeg) {
        int nak = AstroUtils.nakshatraIndex(moonLongitudeDeg);
        // starting lord index: Nakshatra 0 -> KETU, 1 -> VENUS ... (we map according to ORDER cyclically)
        int seqIndex = nak % ORDER.length;
        this.startingLord = ORDER[seqIndex];
        double posInNak = (AstroUtils.normalize(moonLongitudeDeg) % AstroUtils.DEG_PER_NAKSHATRA);
        this.fractionUsed = posInNak / AstroUtils.DEG_PER_NAKSHATRA;
    }

    public double yearsToCurrentMahadashaEnd() {
        double totalYears = getCurrentMahadashaYears();
        return totalYears * (1.0 - fractionUsed);
    }

    private double getCurrentMahadashaYears() {
        for (int i = 0; i < ORDER.length; ++i) {
            if (ORDER[i].equals(startingLord)) return YEARS[i];
        }
        return 0;
    }

    public static List<Mahadasha> computeVimshottari(Chart chart, java.time.LocalDate birthDate) {
        // approximate calculation: find moon nakshatra fraction and compute remaining years for starting lord
        double moon = chart.getPlanet("MOON");
        int nak = AstroUtils.nakshatraIndex(moon);
        double degInNak = (AstroUtils.normalize(moon) % AstroUtils.DEG_PER_NAKSHATRA);
        double frac = degInNak / AstroUtils.DEG_PER_NAKSHATRA; // 0..1 used portion
        int startIndex = nak % ORDER.length;
        List<Mahadasha> out = new ArrayList<>();
        // compute remaining years of starting lord
        double remYears = (1.0 - frac) * YEARS[startIndex];
        LocalDate end = birthDate.plusDays((long)(remYears * 365.25));
        out.add(new Mahadasha(ORDER[startIndex], birthDate, end));
        // fill next 5 for report
        LocalDate curStart = end;
        for (int i = 1; i <= 5; ++i) {
            int idx = (startIndex + i) % ORDER.length;
            double years = YEARS[idx];
            LocalDate curEnd = curStart.plusDays((long)(years * 365.25));
            out.add(new Mahadasha(ORDER[idx], curStart, curEnd));
            curStart = curEnd;
        }
        return out;
    }

    public static Map<String, Object> computeVimshottari(Chart chart, BirthData bd) {
        var list = computeVimshottari(chart, bd.getLocalDateTime().toLocalDate());
        Map<String,Object> m = new HashMap<>();
        m.put("mahadashas", list);
        return m;
    }
}
