package com.yugalAI.yugal.service.results;

import com.yugalAI.yugal.service.VimshottariDasha;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Collections;

@Getter
@AllArgsConstructor
public final class MatchResult {
    public final AshtakootaResult ashtakoota;
    public final ManglikResult manglik;
    public final DashaResult dasha;
    public final AspectResult aspects;
    public final String recommendation;

    // convenience placeholder if needed
    public static MatchResult placeholder() {
        return new MatchResult(new AshtakootaResult(Collections.emptyMap(), 0.0),
                new ManglikResult(false, false, true),
                new DashaResult(new VimshottariDasha(0.0), new VimshottariDasha(0.0), true),
                new AspectResult(false, false),
                "Placeholder");
    }
}
