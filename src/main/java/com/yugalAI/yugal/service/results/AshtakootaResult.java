package com.yugalAI.yugal.service.results;

import lombok.AllArgsConstructor;

import java.util.Map;

@AllArgsConstructor
public final class AshtakootaResult {
    public final Map<String, Double> scores;
    public final double total;
}
