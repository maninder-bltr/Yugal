package com.yugalAI.yugal.service.results;

import com.yugalAI.yugal.service.VimshottariDasha;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public final class DashaResult {
    public final VimshottariDasha groomDasha;
    public final VimshottariDasha brideDasha;
    public final boolean compatible;
}
