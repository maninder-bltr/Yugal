package com.yugalAI.yugal.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "user_suggestions")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class UserSuggestion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne
    @JoinColumn(name = "suggested_user_id", nullable = false)
    private User suggestedUser;

    @Column(name = "match_score", nullable = false)
    private Double matchScore;

    @Column(name = "astro_score") private Double astroScore;
    @Column(name = "interest_score") private Double interestScore;
    @Column(name = "culture_score") private Double cultureScore;
    @Column(name = "geo_score") private Double geoScore;

    @Column(name = "suggested_on", nullable = false)
    private LocalDate suggestedOn = LocalDate.now();
}
