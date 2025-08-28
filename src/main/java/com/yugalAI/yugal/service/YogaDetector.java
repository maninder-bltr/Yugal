package com.yugalAI.yugal.service;

import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.utils.AstroUtils;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;

import static com.yugalAI.yugal.dto.DataTables.KENDRAS;
import static com.yugalAI.yugal.dto.DataTables.TRIKONAS;

@Service
public final class YogaDetector {

    public List<String> detect(Chart chart) {
        List<String> yogas = Collections.synchronizedList(new ArrayList<>());

        CompletableFuture<Void> manglikFuture = CompletableFuture.runAsync(() -> {
            if (isManglik(chart)) yogas.add("Manglik Dosha");
        });

        CompletableFuture<Void> kaalSarpFuture = CompletableFuture.runAsync(() -> {
            if (isKaalSarp(chart)) yogas.add("Kaal Sarp Yoga");
        });

        CompletableFuture<Void> gajaKesariFuture = CompletableFuture.runAsync(() -> {
            if (isGajaKesari(chart)) yogas.add("Gaja Kesari Yoga");
        });

        CompletableFuture<Void> rajYogaFuture = CompletableFuture.runAsync(() -> {
            if (isBasicRajYoga(chart)) yogas.add("Raja Yoga");
        });

        CompletableFuture.allOf(manglikFuture, kaalSarpFuture, gajaKesariFuture, rajYogaFuture).join();
        return yogas;
    }

    static boolean isManglik(Chart chart) {
        double mars = chart.getPlanet("MARS");
        int marsHouse = houseFromAsc(chart, mars);
        return switch (marsHouse) {
            case 1,2,4,7,8,12 -> true;
            default -> false;
        };
    }

    private static int houseFromAsc(Chart chart, double deg) {
        // compute house number (1..12) using whole-sign from ascendant (simpler)
        int ascRashi = AstroUtils.rashiIndex(chart.ascendant);
        int planetRashi = AstroUtils.rashiIndex(deg);
        int offset = (planetRashi - ascRashi + 12) % 12;
        return offset + 1;
    }

    static boolean isKaalSarp(Chart chart) {
        double rahu = chart.getPlanet("NORTH_NODE");
        double ketu = chart.getPlanet("SOUTH_NODE");
        // check if all other planets are between Rahu and Ketu (short arc)
        double start = AstroUtils.normalize(rahu);
        double end = AstroUtils.normalize(ketu);
        // ensure start->end covers 180 and planets in between (simple approach)
        for (String p : chart.planetLongitudes.keySet()) {
            if (p.equals("NORTH_NODE") || p.equals("SOUTH_NODE")) continue;
            double pl = AstroUtils.normalize(chart.getPlanet(p));
            if (!isBetweenShortArc(start, end, pl)) return false;
        }
        return true;
    }

    private static boolean isBetweenShortArc(double start, double end, double x) {
        // returns true if x is between start (exclusive) and end (exclusive) going forward mod360
        if (start < end) return x > start && x < end;
        else return x > start || x < end;
    }

    static boolean isGajaKesari(Chart chart) {
        double moon = chart.getPlanet("MOON");
        double jup = chart.getPlanet("JUPITER");
        int diff = Math.abs(AstroUtils.rashiIndex(moon) - AstroUtils.rashiIndex(jup));
        diff = diff % 12;
        return diff == 0 || diff == 3 || diff == 4 || diff == 6 || diff == 9; // rough kendras/trikonas
    }

    // ---------- NEW: Basic Raj Yoga detection ----------
    public static boolean isBasicRajYoga(Chart chart) {
        // 1) determine lords of kendras and trikonas
        Set<String> kendraLords = new HashSet<>();
        Set<String> trikonaLords = new HashSet<>();

        for (int h : KENDRAS) {
            String lord = lordOfHouse(h, chart);
            if (lord != null) kendraLords.add(lord);
        }
        for (int h : TRIKONAS) {
            String lord = lordOfHouse(h, chart);
            if (lord != null) trikonaLords.add(lord);
        }

        // If no lords found (shouldn't happen) => no yoga
        if (kendraLords.isEmpty() || trikonaLords.isEmpty()) return false;

        // 2) check conjunction (same sign), aspect, or parivartana (mutual exchange)
        for (String kLord : kendraLords) {
            double kLon = chart.getPlanet(kLord);
            if (Double.isNaN(kLon)) continue;
            int kSign = AstroUtils.rashiIndex(kLon);

            for (String tLord : trikonaLords) {
                double tLon = chart.getPlanet(tLord);
                if (Double.isNaN(tLon)) continue;
                int tSign = AstroUtils.rashiIndex(tLon);

                // 2A. Conjunction (same sign)
                if (kSign == tSign) return true;

                // 2B. Vedic aspect (either direction)
                if (planetAspectsPlanet(chart, kLord, tLord) || planetAspectsPlanet(chart, tLord, kLord)) return true;

                // 2C. Parivartana (mutual exchange) -> kLord in sign ruled by tLord AND tLord in sign ruled by kLord
                if (isMutualExchange(kLord, tLord, chart)) return true;
            }
        }

        return false;
    }

    // ---------- Helpers ----------

    /**
     * Returns the sign lord (planet name string) of the sign that is cusp of the given house number.
     * e.g. if house 5 cusp is at 100°, that's rashiIndex 3 (Cancer), and lord of Cancer is MOON.
     */
    private static String lordOfHouse(int houseNumber, Chart chart) {
        if (chart.getAllCusps() == null || chart.getAllCusps().length < 13) return null;
        // SwissEph cusps[] usually stores cusps[1..12]
        double cuspDeg = chart.getHouseCusp(houseNumber); // expect 1-based indexing
        int rashi = AstroUtils.rashiIndex(cuspDeg);
        return signLordByRashi(rashi);
    }

    private static String signLordByRashi(int rashiIndex) {
        return switch (rashiIndex) {
            case 0 -> "MARS";     // Aries
            case 1 -> "VENUS";    // Taurus
            case 2 -> "MERCURY";  // Gemini
            case 3 -> "MOON";     // Cancer
            case 4 -> "SUN";      // Leo
            case 5 -> "MERCURY";  // Virgo
            case 6 -> "VENUS";    // Libra
            case 7 -> "MARS";     // Scorpio
            case 8 -> "JUPITER";  // Sagittarius
            case 9 -> "SATURN";   // Capricorn
            case 10 -> "SATURN";  // Aquarius
            case 11 -> "JUPITER"; // Pisces
            default -> null;
        };
    }

    /**
     * Vedic aspects: default 7th aspect; Mars -> 4th,7th,8th; Jupiter -> 5th,7th,9th; Saturn -> 3rd,7th,10th.
     * Here we implement aspect check by sign index.
     */
    private static boolean planetAspectsPlanet(Chart chart, String fromPlanet, String toPlanet) {
        double fromLon = chart.getPlanet(fromPlanet);
        double toLon = chart.getPlanet(toPlanet);
        if (Double.isNaN(fromLon) || Double.isNaN(toLon)) return false;
        int fromSign = AstroUtils.rashiIndex(fromLon);
        int toSign = AstroUtils.rashiIndex(toLon);

        int[] offsets = getAspectOffsets(fromPlanet);
        for (int off : offsets) {
            int aspSign = (fromSign + off) % 12;
            if (aspSign == toSign) return true;
        }
        return false;
    }

    private static int[] getAspectOffsets(String planet) {
        // offsets measured as number of signs ahead from planet's sign (0-based)
        return switch (planet) {
            case "MARS" -> new int[]{3, 6, 7};     // 4th (3), 7th (6), 8th (7)
            case "JUPITER" -> new int[]{4, 6, 8};  // 5th, 7th, 9th
            case "SATURN" -> new int[]{2, 6, 9};   // 3rd, 7th, 10th
            default -> new int[]{6};               // default 7th aspect
        };
    }

    /**
     * Parivartana: mutual exchange of signs between two lords.
     * True if signOccupied(lordA) is a sign ruled by lordB AND signOccupied(lordB) is a sign ruled by lordA.
     */
    private static boolean isMutualExchange(String lordA, String lordB, Chart chart) {
        // get sign occupied
        double aLon = chart.getPlanet(lordA);
        double bLon = chart.getPlanet(lordB);
        if (Double.isNaN(aLon) || Double.isNaN(bLon)) return false;
        int aSign = AstroUtils.rashiIndex(aLon);
        int bSign = AstroUtils.rashiIndex(bLon);

        // get signs ruled by lordA and lordB
        Set<Integer> signsRuledByA = signsRuledBy(lordA);
        Set<Integer> signsRuledByB = signsRuledBy(lordB);

        return signsRuledByB.contains(aSign) && signsRuledByA.contains(bSign);
    }

    /**
     * Returns the set of rashi indices (0..11) that a planet rules (natural rulership).
     * Uses the conventional mapping: Mars -> Aries(0),Scorpio(7); Venus -> Taurus(1),Libra(6); etc.
     */
    private static Set<Integer> signsRuledBy(String planet) {
        return switch (planet) {
            case "MARS" -> Set.of(0, 7);
            case "VENUS" -> Set.of(1, 6);
            case "MERCURY" -> Set.of(2, 5);
            case "MOON" -> Set.of(3);
            case "SUN" -> Set.of(4);
            case "JUPITER" -> Set.of(8, 11);
            case "SATURN" -> Set.of(9, 10);
            default -> Collections.emptySet();
        };
    }

    /**
     * Determine house number (1..12) for a planet using cusps[] (assumes cusps[1..12] populated).
     * If cusps are not present, falls back to whole-sign house (using ascendant).
     */
    private static int houseFromCusps(Chart chart, double planetLon) {
        if (chart.getAllCusps() != null && chart.getAllCusps().length >= 13) {
            double p = AstroUtils.normalize(planetLon);
            // iterate houses 1..12, find interval cusp[i] -> cusp[i+1]
            for (int i = 1; i <= 12; i++) {
                double start = AstroUtils.normalize(chart.getHouseCusp(i));
                double end = AstroUtils.normalize(chart.getHouseCusp(i == 12 ? 1 : i + 1));
                if (start < end) {
                    if (p >= start && p < end) return i;
                } else {
                    // wrap-around case
                    if (p >= start || p < end) return i;
                }
            }
            // fallback
        }
        // fallback to whole-sign from ascendant
        int ascRashi = AstroUtils.rashiIndex(chart.ascendant);
        int pRashi = AstroUtils.rashiIndex(planetLon);
        int offset = (pRashi - ascRashi + 12) % 12;
        return offset + 1;
    }
}
