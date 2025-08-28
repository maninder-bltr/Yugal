package com.yugalAI.yugal.service;

import com.yugalAI.yugal.model.BirthData;
import com.yugalAI.yugal.model.Chart;

public interface EphemerisService {
    Chart computeChart(BirthData birthData) throws Exception;
}
