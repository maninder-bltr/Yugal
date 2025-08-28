package com.yugalAI.yugal.dto;

import com.yugalAI.yugal.entity.User;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ScoredCandidate {
    User candidate;
    int rawGuna;
    double prefScore;
    double geoScore;
    double interactionScore;
    double compositeScore;
    double interestScore;
    double cultureScore;
}
