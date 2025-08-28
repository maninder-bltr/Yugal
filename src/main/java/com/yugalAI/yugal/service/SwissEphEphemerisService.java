package com.yugalAI.yugal.service;

import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import swisseph.SweConst;
import swisseph.SweDate;
import swisseph.SwissEph;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class SwissEphEphemerisService implements EphemerisService {

    private final SwissEph swe;
    private final String ephDataPath;
    private final String nativeLibPath;
    private final int siderealMode = 0;
    private static final int[] PLANETS = {
            SweConst.SE_SUN, SweConst.SE_MOON, SweConst.SE_MARS, SweConst.SE_MERCURY,
            SweConst.SE_JUPITER, SweConst.SE_VENUS, SweConst.SE_SATURN, SweConst.SE_TRUE_NODE
    };

    // Thread-local SwissEph → safe for parallel virtual threads
    private final ThreadLocal<SwissEph> threadLocalSWE;

    public SwissEphEphemerisService(
            @Value("${kundali.swiss.eph-path:./libs/ephe}") String ephDataPath,
            @Value("${kundali.swiss.native-lib-path:./libs/native}") String nativeLibPath,
            @Value("${kundali.swiss.ayanamsa:LAHIRI}") String ayanamsa) {

        this.ephDataPath = ephDataPath;
        this.nativeLibPath = nativeLibPath;
        // try to help native loading
        System.setProperty("jna.library.path", nativeLibPath);
        this.swe = new SwissEph(ephDataPath);

        int sidmode = switch (ayanamsa.toUpperCase()) {
            case "RAMAN" -> SweConst.SE_SIDM_RAMAN;
            case "KRISHNAMURTI" -> SweConst.SE_SIDM_KRISHNAMURTI;
            default -> SweConst.SE_SIDM_LAHIRI;
        };
        // Set JNA lib path once
        System.setProperty("jna.library.path", nativeLibPath);

        // Init thread-local with full setup
        this.threadLocalSWE = ThreadLocal.withInitial(() -> {
            SwissEph swe = new SwissEph(ephDataPath);
            swe.swe_set_sid_mode(siderealMode, 0, 0);
            return swe;
        });
    }

    @Override
    public Chart computeChart(BirthData birthData) throws Exception {
        SwissEph swe = threadLocalSWE.get(); // safe per-thread instance
        ZonedDateTime zdt = ZonedDateTime.of(birthData.getLocalDateTime(), birthData.getZoneId());
        ZonedDateTime utc = zdt.withZoneSameInstant(ZoneId.of("UTC"));
        int year = utc.getYear();
        int month = utc.getMonthValue();
        int day = utc.getDayOfMonth();
        double hour = utc.getHour() + utc.getMinute() / 60.0 + utc.getSecond() / 3600.0 + utc.getNano() / 3_600_000_000_000.0;

        double jdUt = SweDate.getJulDay(year, month, day, hour, SweDate.SE_GREG_CAL);

        Map<String, Double> planetLongs = new HashMap<>();
        StringBuffer serr = new StringBuffer();
        int flags = SweConst.SEFLG_SWIEPH | SweConst.SEFLG_SIDEREAL;
        for (int ipl : PLANETS) {
            double[] xx = new double[6];
            int ret = swe.swe_calc_ut(jdUt, ipl, flags, xx, serr);
            if (ret < 0) {
                throw new IllegalStateException("swe_calc_ut failed for planet " + ipl + ": " + serr.toString());
            }
            double lon = normalize(xx[0]);
            String key = mapPlanetKey(ipl);
            planetLongs.put(key, lon);
        }

        // north/south node
        double northNode = planetLongs.getOrDefault("NORTH_NODE", Double.NaN);
        planetLongs.put("SOUTH_NODE", normalize(northNode + 180.0));

        double[] cusps = new double[13];
        double[] ascmc = new double[10];
        swe.swe_houses(jdUt, 0, birthData.getLatitude(), birthData.getLongitude(), 'P', cusps, ascmc);
        double asc = normalize(ascmc[0]);

        return new Chart(planetLongs, asc, cusps);
    }

    private static double normalize(double deg) {
        deg = deg % 360.0;
        if (deg < 0) deg += 360.0;
        return deg;
    }

    private static String mapPlanetKey(int ipl) {
        return switch (ipl) {
            case SweConst.SE_SUN -> "SUN";
            case SweConst.SE_MOON -> "MOON";
            case SweConst.SE_MARS -> "MARS";
            case SweConst.SE_MERCURY -> "MERCURY";
            case SweConst.SE_JUPITER -> "JUPITER";
            case SweConst.SE_VENUS -> "VENUS";
            case SweConst.SE_SATURN -> "SATURN";
            case SweConst.SE_TRUE_NODE -> "NORTH_NODE";
            default -> "PL" + ipl;
        };
    }
}
