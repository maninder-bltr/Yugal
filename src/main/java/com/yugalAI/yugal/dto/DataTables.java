package com.yugalAI.yugal.dto;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

// -------------------------
// Small static helper classes: DataTables & AstroUtils
// -------------------------
public final class DataTables {
    public static final String[] RASHI_NAMES = {
            "Aries","Taurus","Gemini","Cancer","Leo","Virgo","Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces"
    };

    public static final String[] NAKSHATRA_NAMES = {
            "Ashwini","Bharani","Krittika","Rohini","Mrigashira","Ardra","Punarvasu","Pushya","Ashlesha",
            "Magha","PurvaPhalguni","UttaraPhalguni","Hasta","Chitra","Swati","Vishakha","Anuradha","Jyeshtha",
            "Mula","PurvaAshadha","UttaraAshadha","Shravana","Dhanishta","Shatabhisha","PurvaBhadrapada","UttaraBhadrapada","Revati"
    };

    // rashi -> varna (higher number = higher varna)
    public static final Map<String,Integer> RASHI_TO_VARNA = Map.ofEntries(
            Map.entry("Cancer", 4), Map.entry("Scorpio",4), Map.entry("Pisces",4),
            Map.entry("Aries", 3), Map.entry("Leo",3), Map.entry("Sagittarius",3),
            Map.entry("Taurus",2), Map.entry("Virgo",2), Map.entry("Capricorn",2),
            Map.entry("Gemini",1), Map.entry("Libra",1), Map.entry("Aquarius",1)
    );

    // Nakshatra -> Nadi (sample canonical mapping)
    public static final String[] NAKSHATRA_TO_NADI = {
            "Adi","Antya","Madhya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya","Adi","Madhya","Antya"
    };

    // Nakshatra -> Gana
    public static final String[] NAKSHATRA_TO_GANA = {
            "Deva","Deva","Deva","Deva","Manushya","Manushya","Manushya","Manushya","Rakshasa","Rakshasa","Rakshasa","Rakshasa","Deva","Deva","Deva","Deva","Manushya","Manushya","Manushya","Manushya","Rakshasa","Rakshasa","Rakshasa","Rakshasa","Deva","Deva","Deva"
    };

    // Nakshatra -> Yoni (canonical)
    public static final String[] NAKSHATRA_TO_YONI = {
            "Horse","Elephant","Cow","Serpent","Deer","Dog","Cat","Sheep","Rat","Horse","Cow","Cow","Hand","Tiger","Buffalo","Peacock","Mongoose","Lion","Dog","Elephant","Elephant","Monkey","Bull","Horse","Lion","Sheep","Fish"
    };

    // Yoni compatibility map (partial canonical scores 0..4). Fill common entries; fallback used otherwise.
    private static final Map<String, Map<String, Integer>> YONI_COMPAT = new HashMap<>();
    static {
        // symmetric entries example (not exhaustive — you can extend by loading JSON tables)
        putYoniPair("Horse","Horse",4);
        putYoniPair("Cow","Buffalo",3);
        putYoniPair("Cow","Cow",4);
        putYoniPair("Elephant","Elephant",4);
        putYoniPair("Dog","Dog",4);
        putYoniPair("Rat","Rat",4);
        // fallback: similar animals => 3 otherwise 2
    }

    private static void putYoniPair(String a, String b, int score) {
        YONI_COMPAT.computeIfAbsent(a, k -> new HashMap<>()).put(b, score);
        YONI_COMPAT.computeIfAbsent(b, k -> new HashMap<>()).put(a, score);
    }

    public static Integer getYoniCompatibility(String a, String b) {
        return YONI_COMPAT.getOrDefault(a, Collections.emptyMap()).get(b);
    }

    // Bhakoot points mapping by rashi distance d = (groom - bride) mod 12
    public static final int[] BHAKOOT_POINTS = {
            0, 7, 0, 3, 7, 5, 0, 5, 7, 3, 7, 0
    };

    // Planet friendship table used for GrahaMaitri
    public static final Map<String, String[]> PLANET_FRIENDS = Map.of(
            "SUN", new String[]{"MOON","MARS","JUPITER"},
            "MOON", new String[]{"SUN","MERCURY"},
            "MARS", new String[]{"SUN","MOON","JUPITER"},
            "MERCURY", new String[]{"JUPITER","VENUS"},
            "JUPITER", new String[]{"SUN","MOON"},
            "VENUS", new String[]{"MERCURY","SATURN"},
            "SATURN", new String[]{"MERCURY","VENUS"}
    );

    // Common malefic list used for quick aspect checks
    public static final String[] MALEFICS = new String[] { "MARS", "SATURN", "SUN", "NORTH_NODE", "SOUTH_NODE" };

    // Vimshottari dasha order & years
    public static final String[] DASHA_ORDER = { "KETU","VENUS","SUN","MOON","MARS","RAHU","JUPITER","SATURN","MERCURY" };
    public static final int[] DASHA_YEARS = { 7, 20, 6, 10, 7, 18, 16, 19, 17 };

    public static final int[] KENDRAS = {1,4,7,10};
    public static final int[] TRIKONAS = {1,5,9};

    private DataTables() {}
}
