package com.yugalAI.yugal.utils;

public final class AstroUtils {
    public static final double DEG_PER_RASHI = 30.0;
    public static final double DEG_PER_NAKSHATRA = 360.0 / 27.0;

    public static double normalize(double deg) {
        deg = deg % 360.0;
        if (deg < 0) deg += 360.0;
        return deg;
    }

    public static int rashiIndex(double deg) {
        return (int) Math.floor(normalize(deg) / DEG_PER_RASHI);
    }

    public static String rashiName(int idx) {
        String[] r = {"Aries","Taurus","Gemini","Cancer","Leo","Virgo","Libra","Scorpio","Sagittarius","Capricorn","Aquarius","Pisces"};
        return r[idx % 12];
    }

    public static double degInSign(double deg) {
        double nd = normalize(deg);
        return nd % DEG_PER_RASHI;
    }

    public static int nakshatraIndex(double deg) {
        return (int) Math.floor(normalize(deg) / DEG_PER_NAKSHATRA);
    }
}
