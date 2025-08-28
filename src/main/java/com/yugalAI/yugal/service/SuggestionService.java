package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.ScoredCandidate;
import com.yugalAI.yugal.entity.User;
import com.yugalAI.yugal.entity.UserInteraction;
import com.yugalAI.yugal.enums.ManglikReference;
import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.repository.UserInteractionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.*;

@Service
public class SuggestionService {
    private final UserInteractionRepository interactionRepository;
    private final EphemerisService ephemerisService;
    private final KundaliMatcher kundaliMatcher;

    public SuggestionService(UserInteractionRepository interactionRepository, EphemerisService ephemerisService, KundaliMatcher kundaliMatcher) {
        this.interactionRepository = interactionRepository;
        this.ephemerisService = ephemerisService;
        this.kundaliMatcher = kundaliMatcher;
    }

    // weights — make these @Value-configurable if you like
    private static final double WEIGHT_GUNA = 60.0;
    private static final double WEIGHT_PREF = 15.0;
    private static final double WEIGHT_CULTURE = 10.0;
    private static final double WEIGHT_GEO = 10.0;
    private static final double WEIGHT_INTERACTION = 5.0;

    // ---------- Candidate scoring ----------

    public ScoredCandidate scoreCandidate(User user, User candidate) throws Exception {
        // ASTRO: compute raw Guna (0..36) using existing match logic (ashtakoota)
        int rawGuna = computeGuna(user, candidate); // 0..36

        // PREFERENCES: religion/caste/interests combined -> 0..1
        double prefScore = computePreferenceScore(user, candidate);

        // GEO: 0..1 based on user preference radius
        double geoScore = computeGeoScore(user, candidate);

        // INTERACTION: check history (VIEW/LIKE) with simple mapping -> 0..1
        double interactionScore = computeInteractionScore(user, candidate);

        // CULTURE: religion/caste/language -> 0..1
        double cultureScore = computeCultureScore(user, candidate);

        // Compose weighted points (scale to points)
        double gunaPoints = (rawGuna / 36.0) * WEIGHT_GUNA;        // 0..WEIGHT_GUNA
        double prefPoints = prefScore * WEIGHT_PREF;               // 0..WEIGHT_PREF
        double culturePoints = cultureScore * WEIGHT_CULTURE;      // 0..WEIGHT_CULTURE
        double geoPoints = geoScore * WEIGHT_GEO;                  // 0..WEIGHT_GEO
        double interPoints = interactionScore * WEIGHT_INTERACTION;// 0..WEIGHT_INTERACTION

        double composite = gunaPoints + prefPoints + culturePoints + geoPoints + interPoints;

        // Bonuses: dosha/yoga complements (flat points)
        // +5 if both Manglik or both non-manglik (depending on local rule)
        if (bothManglik(user, candidate)) composite += 5.0;

        // +3 if share certain positive yoga (e.g., Gaja Kesari)
        if (shareGajaKesari(user, candidate)) composite += 3.0;

        // Cap:
        composite = Math.max(0.0, Math.min(100.0, composite));

        return ScoredCandidate.builder()
                .candidate(candidate)
                .rawGuna(rawGuna)
                .prefScore(prefScore)
                .geoScore(geoScore)
                .interactionScore(interactionScore)
                .compositeScore(composite)
                .build();
    }

    private int computeGuna(User a, User b) throws Exception {
        // Use your existing Kundali matcher: compute Ashtakoota total (0..36)
        var bdA = toBirthData(a);
        var bdB = toBirthData(b);
        var ca = ephemerisService.computeChart(bdA);
        var cb = ephemerisService.computeChart(bdB);
        var asht = kundaliMatcher.computeAshtakoota(ca, cb); // implement/ensure this returns an object with total int
        return (int) Math.max(0, Math.min(36, asht.total));
    }

    private double computePreferenceScore(User a, User b) {
        // religion/caste exact match + interests Jaccard
        double score = 0.0;
        if (a.getPreferences() != null && a.getPreferences().getReligions() != null) {
            // simple substring match or exact CSV parsing
            if (a.getPreferences().getReligions().toLowerCase().contains(getCultureString(b).toLowerCase()))
                score += 0.5;
        }
        // caste
        if (a.getPreferences() != null && a.getPreferences().getCastes() != null) {
            if (a.getPreferences().getCastes().toLowerCase().contains(getCasteString(b).toLowerCase()))
                score += 0.3;
        }
        // interests Jaccard
        Set<String> mine = loadInterests(a.getId());
        Set<String> theirs = loadInterests(b.getId());
        double jaccard = jaccard(mine, theirs);
        score += 0.2 * jaccard;

        return Math.max(0.0, Math.min(1.0, score));
    }

    private double computeGeoScore(User a, User b) {
        Integer radius = (a.getPreferences() != null) ? a.getPreferences().getLocationRadiusKm() : null;
        if (radius == null || radius <= 0) return 0.0;
        double d = distanceKm(a.getLatitude(), a.getLongitude(), b.getLatitude(), b.getLongitude());
        if (d > radius) return 0.0;
        return Math.max(0.0, 1.0 - (d / radius)); // closer -> higher
    }

    private double computeInteractionScore(User a, User b) {
        List<UserInteraction> list =
                interactionRepository.findRecentBetween(a.getId(), b.getId());
        if (list == null || list.isEmpty()) return 0.0;
        // map: VIEW -> 0.2, LIKE -> 0.8, MATCH -> 1.0, BLOCK -> -1 (we already filtered BLOCK earlier)
        double best = 0.0;
        for (var it : list) {
            switch (it.getInteractionType()) {
                case VIEW -> best = Math.max(best, 0.2);
                case LIKE -> best = Math.max(best, 0.8);
                case MATCH -> best = 1.0;
                default -> {}
            }
        }
        return best;
    }

    private double computeCultureScore(User a, User b) {
        if (a == null || b == null) return 0.0;

        String prefRelCsv = (a.getPreferences() == null) ? null : a.getPreferences().getReligions();
        String prefCasteCsv = (a.getPreferences() == null) ? null : a.getPreferences().getCastes();

        // Candidate values (try preferences first, else direct)
        String candRel = (b.getPreferences() != null && b.getPreferences().getReligions() != null)
                ? b.getPreferences().getReligions()
                : ""; // or pull from CulturalProfile if you have one
        String candCaste = (b.getPreferences() != null && b.getPreferences().getCastes() != null)
                ? b.getPreferences().getCastes()
                : "";

        double score = 0.0;
        if (prefRelCsv != null && !prefRelCsv.isBlank()) {
            // simple CSV substring matching — normalize to lower-case
            if (Arrays.stream(prefRelCsv.split(",")).map(String::trim).map(String::toLowerCase)
                    .anyMatch(x -> candRel.toLowerCase().contains(x))) {
                score += 0.6;
            }
        } else {
            // fallback: if both users have same religion value, award partial
            String aRel = (a.getPreferences() != null && a.getPreferences().getReligions() != null) ?
                    a.getPreferences().getReligions() : "";
            if (!aRel.isBlank() && !candRel.isBlank() &&
                    Arrays.stream(aRel.split(",")).map(String::trim).map(String::toLowerCase)
                            .anyMatch(x -> candRel.toLowerCase().contains(x))) {
                score += 0.6;
            }
        }

        if (prefCasteCsv != null && !prefCasteCsv.isBlank()) {
            if (Arrays.stream(prefCasteCsv.split(",")).map(String::trim).map(String::toLowerCase)
                    .anyMatch(x -> candCaste.toLowerCase().contains(x))) {
                score += 0.4;
            }
        } else {
            // fallback: direct caste equality
            String aCaste = (a.getPreferences() != null && a.getPreferences().getCastes() != null) ?
                    a.getPreferences().getCastes() : "";
            if (!aCaste.isBlank() && !candCaste.isBlank() &&
                    Arrays.stream(aCaste.split(",")).map(String::trim).map(String::toLowerCase)
                            .anyMatch(x -> candCaste.toLowerCase().contains(x))) {
                score += 0.4;
            }
        }

        // clamp to 0..1
        return Math.max(0.0, Math.min(1.0, score));
    }

    // ---------- helpers & simple detectors (placeholders) ----------

    public boolean isBlockedBy(User user, User candidate) {
        Set<UUID> blocked = interactionRepository.findBlockedByUser(user.getId());
        return blocked.contains(candidate.getId());
    }

    public boolean genderFilter(User user, User candidate) {
        if (user.getGender() == null || candidate.getGender() == null) return true;
        return user.getGender() != candidate.getGender(); // tweak per app logic
    }

    public boolean ageFilter(User user, User candidate) {
        if (user.getPreferences() == null) return true;
        Integer min = user.getPreferences().getAgeMin();
        Integer max = user.getPreferences().getAgeMax();
        if (min == null && max == null) return true;
        int age = Period.between(candidate.getDob(), LocalDate.now()).getYears();
        if (min != null && age < min) return false;
        return max == null || age <= max;
    }

    public boolean locationFilter(User user, User candidate) {
        Integer r = (user.getPreferences() == null) ? null : user.getPreferences().getLocationRadiusKm();
        if (r == null || r <= 0) return true;
        return distanceKm(user.getLatitude(), user.getLongitude(), candidate.getLatitude(), candidate.getLongitude()) <= r;
    }

    public boolean culturalFilter(User user, User candidate) {
        // simple CSV substring; you can replace with normalized enums or CulturalProfile
        String prefRel = (user.getPreferences() == null) ? null : user.getPreferences().getReligions();
        if (prefRel == null || prefRel.isBlank()) return true;
        return prefRel.toLowerCase().contains(getCultureString(candidate).toLowerCase());
    }

    private boolean bothManglik(User a, User b) {
        try {
            Chart ca = ephemerisService.computeChart(toBirthData(a));
            Chart cb = ephemerisService.computeChart(toBirthData(b));
            boolean ma = kundaliMatcher.isManglik(ca, ManglikReference.LAGNA);
            boolean mb = kundaliMatcher.isManglik(cb, ManglikReference.LAGNA);
            return ma == mb && ma; // both manglik true
        } catch (Exception e) {
            return false;
        }
    }

    private boolean shareGajaKesari(User a, User b) {
        // use your YogaDetector; simple placeholder returning false if unavailable
        try {
            var ca = ephemerisService.computeChart(toBirthData(a));
            var cb = ephemerisService.computeChart(toBirthData(b));
            return kundaliMatcher.shareYoga(ca, cb, "GAJA_KESARI"); // implement in matcher or use YogaDetector
        } catch (Exception e) {
            return false;
        }
    }

    // small helpers
    private double jaccard(Set<String> a, Set<String> b) {
        if (a == null || a.isEmpty() || b == null || b.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(a); inter.retainAll(b);
        Set<String> union = new HashSet<>(a); union.addAll(b);
        return (double) inter.size() / (double) union.size();
    }

    private Set<String> loadInterests(UUID userId) {
//        if (userId == null) return Collections.emptySet();
//        try {
//            Set<String> values = userInterestRepo.findValuesByUserId(userId);
//            if (values == null || values.isEmpty()) return Collections.emptySet();
//            // normalize to lower-case trimmed set
//            return values.stream()
//                    .filter(Objects::nonNull)
//                    .map(String::trim)
//                    .filter(s -> !s.isEmpty())
//                    .map(String::toLowerCase)
//                    .collect(Collectors.toSet());
//        } catch (Exception e) {
//            // if repo fails for any reason, return empty set (fail-safe)
//            return Collections.emptySet();
//        }
        return Collections.emptySet();
    }

    private String getCultureString(User u) {
        // get religion from CulturalProfile or preferences
        if (u.getPreferences() != null && u.getPreferences().getReligions() != null) return u.getPreferences().getReligions();
        return "";
    }

    private String getCasteString(User u) {
        if (u.getPreferences() != null && u.getPreferences().getCastes() != null) return u.getPreferences().getCastes();
        return "";
    }

    private BirthData toBirthData(User u) {
        return BirthData.builder()
                .name(u.getName())
                .localDateTime(LocalDateTime.of(u.getDob(), u.getBirthTime()))
                .zoneId(ZoneId.of(u.getTimezone()))
                .latitude(u.getLatitude())
                .longitude(u.getLongitude())
                .build();
    }

    // Haversine distance
    private static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371.0088;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat/2)*Math.sin(dLat/2) +
                Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*
                        Math.sin(dLon/2)*Math.sin(dLon/2);
        return 2*R*Math.asin(Math.sqrt(a));
    }









//    private List<User> findPotentialMatches(User user) {
//        // Query based on preferences (e.g., age, gender opposite, location within radius)
//        // Use custom JPQL or Criteria API for filters
//        // Example: Exclude self, blocked users, same gender (assuming heterosexual matching; customize as needed)
//        return userRepository.findAll().stream()
//                .filter(u -> !u.getId().equals(user.getId()))
//                .filter(u -> u.getGender() != user.getGender())  // Example filter
//                .filter(u -> isWithinAgeRange(u, user.getPreferences().getAgeMin(), user.getPreferences().getAgeMax()))
//                .filter(u -> isWithinLocation(user, u, user.getPreferences().getLocationRadiusKm()))
//                .filter(u -> culturalAlignment(user, u))  // Check religions, castes
//                .collect(Collectors.toList());
//    }
//
//    private MatchScore ensureScore(User a, User b, Set<String> myInterests, CulturalProfile myCulture) {
//        var freshAfter = OffsetDateTime.now().minusHours(cacheTtlHours);
//        var cached = matchRepo.findByUserAIdAndUserBId(a.getId(), b.getId()).orElse(null);
//        if (cached != null && cached.getComputedAt().isAfter(freshAfter)) return cached;
//
//        // compute sub-scores
//        double astro = computeAstroScore(a, b);                // 0..1
//        double intr  = computeInterestScore(a, b, myInterests);
//        double cult  = computeCultureScore(a, b, myCulture);
//        double geo   = computeGeoScore(a, b);
//
//        double composite = wAstro*astro + wInterests*intr + wCulture*cult + wGeo*geo;
//
//        MatchScore ms = (cached != null) ? cached : new MatchScore();
//        ms.setUserAId(a.getId());
//        ms.setUserBId(b.getId());
//        ms.setAstroScore(astro);
//        ms.setInterestScore(intr);
//        ms.setCultureScore(cult);
//        ms.setGeoScore(geo);
//        ms.setCompositeScore(composite);
//        ms.setComputedAt(OffsetDateTime.now());
//        return matchRepo.save(ms);
//    }
//
//    // ---------- sub-scores ----------
//
//    private double computeAstroScore(User a, User b) {
//        try {
//            var bdA = toBirthData(a);
//            var bdB = toBirthData(b);
//            var ca = ephemeris.computeChart(bdA);
//            var cb = ephemeris.computeChart(bdB);
//
//            var asht = kundaliMatcher.computeAshtakoota(ca, cb);  // your method returning 0..36
//            double asht01 = clamp01(asht.total / 36.0);
//
//            var mang = kundaliMatcher.computeManglik(ca, cb, ManglikReference.LAGNA);
//            double mang01 = mang.compatible ? 1.0 : 0.0;
//
//            // optional extra: aspects/dasha sandhi light-touch bonus/penalty
//            var aspect = kundaliMatcher.computeAspects(ca, cb);
//            double aspectAdj = (aspect.isNeutral()) ? 0.05 : (aspect.isHarsh() ? -0.05 : 0.1);
//
//            double base = 0.8 * asht01 + 0.2 * mang01;
//            return clamp01(base + aspectAdj);
//        } catch (Exception e) {
//            // fail-safe: if ephemeris fails, return neutral low score
//            return 0.2;
//        }
//    }
//
//    private double computeInterestScore(User a, User b, Set<String> myInterests) {
//        Set<String> other = interestRepo.findValuesByUserId(b.getId());
//        if ((myInterests == null || myInterests.isEmpty()) && (other == null || other.isEmpty())) return 0.0;
//        Set<String> inter = new HashSet<>(myInterests);
//        inter.retainAll(other);
//        Set<String> union = new HashSet<>(myInterests);
//        union.addAll(other);
//        return union.isEmpty() ? 0.0 : (double) inter.size() / union.size(); // Jaccard
//    }
//
//    private double computeCultureScore(User a, User b, CulturalProfile me) {
//        var other = cultureRepo.findByUserId(b.getId()).orElse(null);
//        if (me == null || other == null) return 0.0;
//
//        double score = 0.0;
//        if (safeEq(me.getReligion(), other.getReligion())) score += 0.5;
//        if (safeEq(me.getCaste(), other.getCaste()))       score += 0.3;
//        if (safeEq(me.getLanguage(), other.getLanguage())) score += 0.2;
//        return score; // already 0..1
//    }
//
//    private double computeGeoScore(User a, User b) {
//        var prefs = a.getPreferences();
//        if (prefs == null || prefs.getLocationRadiusKm() == null || prefs.getLocationRadiusKm() <= 0) return 0.0;
//        double d = distanceKm(a.getLatitude(), a.getLongitude(), b.getLatitude(), b.getLongitude());
//        double R = prefs.getLocationRadiusKm();
//        if (d >= R) return 0.0;
//        // closer is better: linear decay
//        return clamp01(1.0 - (d / R));
//    }
//
//    // ---------- helpers ----------
//
//    private static boolean safeEq(String a, String b) {
//        return a != null && b != null && a.equalsIgnoreCase(b);
//    }
//
//    private static String nullToEmpty(String s) { return s == null ? "" : s; }
//
//    private static Set<String> parseCsv(String csv) {
//        if (csv == null || csv.isBlank()) return Set.of();
//        return Arrays.stream(csv.split(","))
//                .map(String::trim)
//                .filter(s -> !s.isEmpty())
//                .collect(Collectors.toSet());
//    }
//
//    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
//
//    private static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
//        double R = 6371.0088; // km
//        double dLat = Math.toRadians(lat2 - lat1);
//        double dLon = Math.toRadians(lon2 - lon1);
//        double a = Math.sin(dLat/2)*Math.sin(dLat/2) +
//                Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*
//                        Math.sin(dLon/2)*Math.sin(dLon/2);
//        return 2*R*Math.asin(Math.sqrt(a));
//    }
//
//    private static BirthData toBirthData(User u) {
//        ZonedDateTime ldt = ZonedDateTime.of(u.getDob(), u.getBirthTime(), ZoneId.of(u.getTimezone()));
//        return new BirthData(
//                ldt.toLocalDateTime(), ZoneId.of(u.getTimezone()),
//                u.getLatitude(), u.getLongitude(), u.getBirthPlace()
//        );
//    }
}
