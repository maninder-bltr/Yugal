package com.yugalAI.yugal.dto;

import java.time.LocalDateTime;

public record BirthRequest(
        String label,
        LocalDateTime localDateTime,
        String zoneId,
        double latitude,
        double longitude
) {}
