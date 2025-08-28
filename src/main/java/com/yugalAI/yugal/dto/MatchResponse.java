package com.yugalAI.yugal.dto;

import java.util.Map;

public record MatchResponse(
        Map<String, Object> ashtakoota,
        Map<String, Object> manglik,
        Map<String, Object> dasha,
        Map<String, Object> aspects,
        String recommendation
) {}
