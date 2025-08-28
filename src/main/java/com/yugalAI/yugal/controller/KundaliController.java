package com.yugalAI.yugal.controller;

import com.yugalAI.yugal.dto.BirthRequest;
import com.yugalAI.yugal.dto.MatchRequest;
import com.yugalAI.yugal.dto.MatchResponse;
import com.yugalAI.yugal.service.KundaliService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/kundali")
public class KundaliController {
    private final KundaliService kundaliService;

    public KundaliController(KundaliService kundaliService) {
        this.kundaliService = kundaliService;
    }

    @PostMapping("/match")
    public ResponseEntity<MatchResponse> match(@RequestBody MatchRequest req) throws Exception {
        return CompletableFuture.supplyAsync(() -> {
            try {
                MatchResponse resp = kundaliService.match(req);
                return ResponseEntity.ok(resp);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, Executors.newVirtualThreadPerTaskExecutor()).join();
    }

    // Add a batch processing endpoint for multiple matches
    @PostMapping("/batch-match")
    public ResponseEntity<List<MatchResponse>> batchMatch(@RequestBody List<MatchRequest> requests) {
        List<CompletableFuture<MatchResponse>> futures = requests.stream()
                .map(req -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return kundaliService.match(req);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }, Executors.newVirtualThreadPerTaskExecutor()))
                .toList();

        List<MatchResponse> responses = futures.stream()
                .map(CompletableFuture::join)
                .toList();

        return ResponseEntity.ok(responses);
    }

    @PostMapping("/create")
    public ResponseEntity<ByteArrayResource> generateKundaliPdf(@RequestBody BirthRequest request) throws Exception {
        byte[] pdfBytes = kundaliService.generateKundaliPdf(request);
        var resource = new ByteArrayResource(pdfBytes);
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.builder("attachment")
                .filename("kundali_" + request.label().replaceAll("\\s+","_") + ".pdf").build());
        headers.setContentLength(pdfBytes.length);

        return new ResponseEntity<>(resource, headers, HttpStatus.OK);
    }
}
