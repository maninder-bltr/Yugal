package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.BirthRequest;
import com.yugalAI.yugal.dto.MatchRequest;
import com.yugalAI.yugal.dto.MatchResponse;
import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;
import com.yugalAI.yugal.service.results.MatchResult;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class KundaliService {

    private final EphemerisService ephemeris;
    private final KundaliMatcher kundaliMatcher;
    private final KundaliPdfRenderer pdfRenderer;
    private final DivisionalCalculator divisionalCalculator;
    private final YogaDetector yogaDetector;

    public KundaliService(EphemerisService ephemeris, KundaliMatcher kundaliMatcher, KundaliPdfRenderer pdfRenderer, DivisionalCalculator divisionalCalculator, YogaDetector yogaDetector) {
        this.ephemeris = ephemeris;
        this.kundaliMatcher = kundaliMatcher;
        this.pdfRenderer = pdfRenderer;
        this.divisionalCalculator = divisionalCalculator;
        this.yogaDetector = yogaDetector;
    }

    public MatchResponse match(MatchRequest req) throws Exception {
        BirthData brideData = toModel(req.personA());
        BirthData groomData = toModel(req.personB());

        MatchResult result = kundaliMatcher.match(groomData, brideData);

        Map<String,Object> asht = Map.of("scores", result.ashtakoota.scores, "total", result.ashtakoota.scores);
        Map<String,Object> mang = Map.of("groomManglik", result.manglik.groomManglik, "brideManglik", result.manglik.brideManglik, "compatible", result.manglik.compatible);
        Map<String,Object> dash = Map.of("groom", result.dasha.groomDasha, "bride", result.dasha.brideDasha, "compatible", result.dasha.compatible);
        Map<String,Object> asp = Map.of("groomAfflictsBride7th", result.aspects.groomAfflictsBride7th, "brideAfflictsGroom7th", result.aspects.brideAfflictsGroom7th);

        return new MatchResponse(asht, mang, dash, asp, result.recommendation);
    }

    private BirthData toModel(BirthRequest b) {
        return new BirthData(b.localDateTime(), ZoneId.of(b.zoneId()), b.latitude(), b.longitude(), b.label());
    }

    public byte[] generateKundaliPdf(BirthRequest req) throws Exception {
        var bd = toModel(req); // Convert DTO -> internal BirthData
        // Parallelize the computation of required data
        CompletableFuture<Chart> chartFuture = CompletableFuture.supplyAsync(() ->
        {
            try {
                return ephemeris.computeChart(bd);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        CompletableFuture<Map<String, String>> divisionalFuture = chartFuture.thenApplyAsync(
                divisionalCalculator::computeDivisions);

        CompletableFuture<List<String>> yogasFuture = chartFuture.thenApplyAsync(
                yogaDetector::detect);

        CompletableFuture<Map<String, Object>> dashaFuture = chartFuture.thenApplyAsync(
                chart -> VimshottariDasha.computeVimshottari(chart, bd));

        // Wait for all futures to complete
        CompletableFuture.allOf(divisionalFuture, yogasFuture, dashaFuture).join();

        // Generate PDF
        return pdfRenderer.renderKundali(
                req.label(),
                bd.getLocalDateTime().toLocalDate().toString(),
                bd.getLocalDateTime().toLocalTime().toString(),
                bd.getLatitude()+", "+bd.getLongitude(),
                chartFuture.get(),
                divisionalFuture.get(),
                yogasFuture.get(),
                dashaFuture.get()
        );
    }
}
