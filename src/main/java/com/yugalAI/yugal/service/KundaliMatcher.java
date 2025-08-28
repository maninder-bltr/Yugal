package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.DataTables;
import com.yugalAI.yugal.enums.ManglikReference;
import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.service.results.*;
import com.yugalAI.yugal.utils.AstroUtils;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;

/**
 * KundaliMatcher
 *
 * Core matching engine implementing:
 *  - Ashtakoota (36-guna) scoring
 *  - Manglik detection (Lagna / Moon / Venus references supported)
 *  - Vimshottari Dasha helper + sandhi check
 *  - Simple Vedic planetary-aspect checks targeting 7th house / Ascendant
 *
 * Notes:
 *  - Assumes EphemerisService.castChart(birthData) returns sidereal planet longitudes and ascendant degrees (0..360).
 *  - Uses Moon's Rashi & Nakshatra for Ashtakoota calculations.
 */
@Service
public final class KundaliMatcher {

    private final EphemerisService ephemeris;

    private final YogaDetector yogaDetector;

    public KundaliMatcher(EphemerisService ephemeris, YogaDetector yogaDetector) {
        this.ephemeris = Objects.requireNonNull(ephemeris);
        this.yogaDetector = yogaDetector;
    }

    /**
     * Primary match method: uses default Manglik reference = LAGNA and dasha sandhi months = 12.
     */
    public MatchResult match(BirthData groom, BirthData bride) throws Exception {
        return match(groom, bride, ManglikReference.LAGNA, 12);
    }

    /**
     * Match with options:
     *
     * @param groomData                     BirthData for person A (groom)
     * @param brideData                     BirthData for person B (bride)
     * @param manglikReference      which reference to use for Manglik check (LAGNA, MOON, VENUS)
     * @param dashaSandhiMonths     numeric threshold in months to treat a Mahadasha transition as "near" (e.g., 6-12)
     */
    public MatchResult match(BirthData groomData, BirthData brideData, ManglikReference manglikReference, int dashaSandhiMonths) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            // Step 1: compute charts concurrently
            var groomFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    return ephemeris.computeChart(groomData);
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }, executor);

            var brideFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    return ephemeris.computeChart(brideData);
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }, executor);

            // Wait for both charts
            Chart groomChart = groomFuture.join();
            Chart brideChart = brideFuture.join();

            // Step 2: run independent compatibility checks in parallel
            var ashtFuture = CompletableFuture.supplyAsync(() -> computeAshtakoota(groomChart, brideChart), executor);
            var mangFuture = CompletableFuture.supplyAsync(() -> computeManglik(groomChart, brideChart, manglikReference), executor);
            var dashaFuture = CompletableFuture.supplyAsync(() -> computeDasha(groomChart, brideChart, dashaSandhiMonths), executor);
            var aspectFuture = CompletableFuture.supplyAsync(() -> computeAspects(groomChart, brideChart), executor);

            // Step 3: combine results once all are done
            return CompletableFuture.allOf(ashtFuture, mangFuture, dashaFuture, aspectFuture)
                    .thenApply(v -> {
                        AshtakootaResult asht = ashtFuture.join();
                        ManglikResult mang = mangFuture.join();
                        DashaResult dasha = dashaFuture.join();
                        AspectResult aspect = aspectFuture.join();

                        String finalRecommendation = deriveRecommendation(asht, mang, dasha, aspect, manglikReference);
                        return new MatchResult(asht, mang, dasha, aspect, finalRecommendation);
                    })
                    .join();
        }
    }

    // -------------------------
    // Compute Ashtakoota (36-guna)
    // -------------------------
    AshtakootaResult computeAshtakoota(Chart ca, Chart cb) {
        double moonA = ca.getPlanet("MOON");
        double moonB = cb.getPlanet("MOON");

        int rashiA = AstroUtils.rashiIndex(moonA);
        int rashiB = AstroUtils.rashiIndex(moonB);
        int nakA = AstroUtils.nakshatraIndex(moonA);
        int nakB = AstroUtils.nakshatraIndex(moonB);

        Map<String, Double> scores = new LinkedHashMap<>();
        scores.put("Varna", scoreVarna(rashiA, rashiB));
        scores.put("Vashya", scoreVashya(rashiA, rashiB));
        scores.put("Tara", scoreTara(nakA, nakB));
        scores.put("Yoni", scoreYoni(nakA, nakB));
        scores.put("GrahaMaitri", scoreGrahaMaitri(rashiA, rashiB));
        scores.put("Gana", scoreGana(nakA, nakB));
        scores.put("Bhakoot", scoreBhakoot(rashiA, rashiB));
        scores.put("Nadi", scoreNadi(nakA, nakB));

        double total = 0.0;
        for (Double v : scores.values()) total += v;

        return new AshtakootaResult(scores, total);
    }

    // Varna (1)
    private double scoreVarna(int rashiA, int rashiB) {
        String nameA = DataTables.RASHI_NAMES[rashiA];
        String nameB = DataTables.RASHI_NAMES[rashiB];
        int varnaA = DataTables.RASHI_TO_VARNA.getOrDefault(nameA, 1);
        int varnaB = DataTables.RASHI_TO_VARNA.getOrDefault(nameB, 1);
        // rule: groom_varna >= bride_varna yields 1 else 0. (Here we treat person B as groom in that check historically —
        // but we'll adopt general approach: if second person's varna >= first's varna -> 1)
        return varnaB >= varnaA ? 1.0 : 0.0;
    }

    // Vashya (2) - simplified canonical mapping using groups
    private double scoreVashya(int rashiA, int rashiB) {
        final Map<String, String> rashiToVashya = Map.ofEntries(
                Map.entry("Aries","Chatushpada"), Map.entry("Taurus","Chatushpada"), Map.entry("Gemini","Manav"),
                Map.entry("Cancer","Jalachara"), Map.entry("Leo","Vanachara"), Map.entry("Virgo","Manav"),
                Map.entry("Libra","Manav"), Map.entry("Scorpio","Keet"), Map.entry("Sagittarius","Chatushpada"),
                Map.entry("Capricorn","Jalachara"), Map.entry("Aquarius","Manav"), Map.entry("Pisces","Jalachara")
        );
        String gA = rashiToVashya.get(DataTables.RASHI_NAMES[rashiA]);
        String gB = rashiToVashya.get(DataTables.RASHI_NAMES[rashiB]);
        if (gA == null || gB == null) return 0.0;
        if (gA.equals(gB)) return 2.0;
        // some friendly cross groups: Chatushpada <-> Jalachara partial
        if ((gA.equals("Chatushpada") && gB.equals("Jalachara")) || (gB.equals("Chatushpada") && gA.equals("Jalachara"))) return 1.0;
        return 0.0;
    }

    // Tara / Dina (3) - mod-9 remainder rule
    private double scoreTara(int nakA, int nakB) {
        int d1 = mod(nakB - nakA, 9);
        int d2 = mod(nakA - nakB, 9);
        boolean bad1 = (d1 == 3 || d1 == 5 || d1 == 7);
        boolean bad2 = (d2 == 3 || d2 == 5 || d2 == 7);
        if (!bad1 && !bad2) return 3.0;
        if (bad1 ^ bad2) return 1.5;
        return 0.0;
    }

    // Yoni (4)
    private double scoreYoni(int nakA, int nakB) {
        String yA = DataTables.NAKSHATRA_TO_YONI[nakA];
        String yB = DataTables.NAKSHATRA_TO_YONI[nakB];
        if (yA.equals(yB)) return 4.0;
        // check explicit compatibility map
        Integer val = DataTables.getYoniCompatibility(yA, yB);
        if (val != null) return val;
        // fallback neutral
        return 2.0;
    }

    // Graha Maitri (5)
    private double scoreGrahaMaitri(int rashiA, int rashiB) {
        String lordA = rashiLord(rashiA);
        String lordB = rashiLord(rashiB);
        String[] friendsOfA = DataTables.PLANET_FRIENDS.getOrDefault(lordA, new String[0]);
        for (String f : friendsOfA) if (f.equals(lordB)) return 5.0;
        // neutral fallback 3
        return 3.0;
    }

    // Gana (6)
    private double scoreGana(int nakA, int nakB) {
        String gA = DataTables.NAKSHATRA_TO_GANA[nakA];
        String gB = DataTables.NAKSHATRA_TO_GANA[nakB];
        if (gA.equals(gB)) return 6.0;
        if ((gA.equals("Deva") && gB.equals("Rakshasa")) || (gA.equals("Rakshasa") && gB.equals("Deva"))) return 0.0;
        return 3.0;
    }

    // Bhakoot (7)
    private double scoreBhakoot(int rashiA, int rashiB) {
        int d = mod(rashiB - rashiA, 12);
        return DataTables.BHAKOOT_POINTS[d];
    }

    // Nadi (8)
    private double scoreNadi(int nakA, int nakB) {
        String nA = DataTables.NAKSHATRA_TO_NADI[nakA];
        String nB = DataTables.NAKSHATRA_TO_NADI[nakB];
        return nA.equals(nB) ? 0.0 : 8.0;
    }

    // -------------------------
    // Manglik checks
    // -------------------------
    private ManglikResult computeManglik(Chart ca, Chart cb, ManglikReference ref) {
        boolean mangA = isManglik(ca, ref);
        boolean mangB = isManglik(cb, ref);
        boolean compat = (mangA == mangB);
        // if both manglik true, commonly considered cancelling; if both false also fine; only mismatch is problematic
        return new ManglikResult(mangA, mangB, compat);
    }

    /**
     * isManglik uses Mars house relative to referenceAsc (Lagna or Moon or Venus).
     * Classic houses that create Mangal Dosha: 1,2,4,7,8,12
     */
    boolean isManglik(Chart chart, ManglikReference ref) {
        double marsDeg = chart.getPlanet("MARS");
        double refAsc;
        switch (ref) {
            case MOON -> refAsc = chart.getPlanet("MOON");
            case VENUS -> refAsc = chart.getPlanet("VENUS");
            default -> refAsc = chart.ascendant;
        }
        int marsHouse = 1 + (int) Math.floor(AstroUtils.normalize(marsDeg - refAsc) / 30.0);
        return (marsHouse == 1 || marsHouse == 2 || marsHouse == 4 || marsHouse == 7 || marsHouse == 8 || marsHouse == 12);
    }

    // -------------------------
    // Dasha (Vimshottari) helper & sandhi check
    // -------------------------
    private DashaResult computeDasha(Chart ca, Chart cb, int dashaSandhiMonths) {
        VimshottariDasha vdA = new VimshottariDasha(ca.getPlanet("MOON"));
        VimshottariDasha vdB = new VimshottariDasha(cb.getPlanet("MOON"));

        // simple heuristic: if either is within dashaSandhiMonths of current mahadasha transition -> caution
        boolean nearTransitionA = vdA.yearsToCurrentMahadashaEnd() * 12.0 <= dashaSandhiMonths;
        boolean nearTransitionB = vdB.yearsToCurrentMahadashaEnd() * 12.0 <= dashaSandhiMonths;
        boolean compatible = nearTransitionA == nearTransitionB; // if only one is near -> potential mismatch
        return new DashaResult(vdA, vdB, compatible);
    }

    // Overloaded wrapper used by default
    private DashaResult computeDasha(Chart ca, Chart cb) {
        // TODO: Use Vimshottari dasha calculation via ephemeris
        return computeDasha(ca, cb, 12);
    }

    // -------------------------
    // Aspects & house checks
    // -------------------------
    private AspectResult computeAspects(Chart ca, Chart cb) {
        boolean groomAfflictsBride7th = planetAspectsHouse(ca, cb);
        boolean brideAfflictsGroom7th = planetAspectsHouse(cb, ca);
        return new AspectResult(groomAfflictsBride7th, brideAfflictsGroom7th);
    }

    /**
     * Check whether any malefic (or provided) planets in source chart aspect the 7th house of target.
     * Uses Vedic special aspects: Mars -> (4,7,8), Jupiter -> (5,7,9), Saturn -> (3,7,10).
     * Others (Sun, Moon, Mercury, Venus, nodes) generally consider 7th aspect.
     */
    private boolean planetAspectsHouse(Chart source, Chart target) {
        double targetAsc = target.ascendant;
        double targetSeventhDeg = AstroUtils.normalize(targetAsc + 180.0);
        int targetSeventhRashi = AstroUtils.rashiIndex(targetSeventhDeg);

        for (String planet : DataTables.MALEFICS) {
            double deg = source.getPlanet(planet);
            if (Double.isNaN(deg)) continue;
            int planetRashi = AstroUtils.rashiIndex(deg);
            // check house equality
            if (planetRashi == targetSeventhRashi) return true;
            // special aspect offsets
            int[] offsets = getSpecialAspectOffsets(planet);
            for (int off : offsets) {
                int aspRashi = (planetRashi + off) % 12;
                if (aspRashi == targetSeventhRashi) return true;
            }
            // default 7th aspect check: (planetRashi + 6) %12 == targetSeventhRashi (already included in offsets)
        }
        return false;
    }

    private int[] getSpecialAspectOffsets(String planet) {
        return switch (planet) {
            case "MARS" -> new int[]{3, 6, 7};     // 4th(3),7th(6),8th(7) counting offset from planet's sign
            case "JUPITER" -> new int[]{4, 6, 8};  // 5th,7th,9th => offsets 4,6,8
            case "SATURN" -> new int[]{2, 6, 9};   // 3rd,7th,10th => offsets 2,6,9
            default -> new int[]{6};               // standard 7th aspect
        };
    }

    // -------------------------
    // Recommendation logic
    // -------------------------
    private String deriveRecommendation(AshtakootaResult asht, ManglikResult mang, DashaResult dasha, AspectResult aspect, ManglikReference mangRef) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "Ashtakoota total: %.1f / 36.0. ", asht.total));
        if (asht.total >= 32) sb.append("Excellent match. ");
        else if (asht.total >= 21) sb.append("Good match. ");
        else if (asht.total >= 18) sb.append("Marginal — proceed with caution. ");
        else sb.append("Poor match (below 18). ");

        if (asht.scores.getOrDefault("Nadi", 0.0) == 0.0) sb.append("Nadi Dosha detected — treat as serious. ");
        if (!mang.compatible) sb.append("Manglik mismatch detected using reference ").append(mangRef).append(" — consult for remedies. ");
        if (aspect.groomAfflictsBride7th || aspect.brideAfflictsGroom7th) sb.append("Malefic aspects affecting 7th house detected — caution. ");
        if (!dasha.compatible) sb.append("Dasha sandhi / transition mismatch detected — consider timing. ");

        // final
        if (asht.total >= 18 && mang.compatible && !aspect.groomAfflictsBride7th && !aspect.brideAfflictsGroom7th && dasha.compatible) {
            sb.append("Overall: MATCH RECOMMENDED.");
        } else {
            sb.append("Overall: MATCH REQUIRES CONSULTATION / REMEDIES.");
        }
        return sb.toString();
    }

    // -------------------------
    // Helpers & small utilities
    // -------------------------
    private int mod(int x, int m) {
        int r = x % m;
        if (r < 0) r += m;
        return r;
    }

    private String rashiLord(int rashiIndex) {
        return switch (rashiIndex) {
            case 0, 7 -> "MARS";
            case 1, 6 -> "VENUS";
            case 2, 5 -> "MERCURY";
            case 3 -> "MOON";
            case 4 -> "SUN";
            case 8, 11 -> "JUPITER";
            case 9, 10 -> "SATURN";
            default -> "MOON";
        };
    }

    public boolean shareYoga(Chart ca, Chart cb, String yogaKey) {
        if (ca == null || cb == null || yogaKey == null) return false;
        try {
            switch (yogaKey.trim().toUpperCase()) {
                case "GAJA_KESARI": return yogaDetector.isGajaKesari(ca) && yogaDetector.isGajaKesari(cb);
                case "MANGLIK": return yogaDetector.isManglik(ca) && yogaDetector.isManglik(cb);
                case "KAAL_SARP": return yogaDetector.isKaalSarp(ca) && yogaDetector.isKaalSarp(cb);
                case "RAJ_YOGA": return yogaDetector.isBasicRajYoga(ca) && yogaDetector.isBasicRajYoga(cb);
                default:
                    List<String> ya = yogaDetector.detect(ca);
                    List<String> yb = yogaDetector.detect(cb);
                    String normalized = yogaKey.trim().toLowerCase();
                    boolean aHas = ya.stream().anyMatch(s -> s.toLowerCase().contains(normalized));
                    boolean bHas = yb.stream().anyMatch(s -> s.toLowerCase().contains(normalized));
                    return aHas && bHas;
            }
        } catch (Exception e) {
            return false;
        }
    }
}
