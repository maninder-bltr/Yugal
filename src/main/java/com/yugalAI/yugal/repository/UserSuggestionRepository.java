package com.yugalAI.yugal.repository;

import com.yugalAI.yugal.entity.UserSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface UserSuggestionRepository extends JpaRepository<UserSuggestion, UUID> {
    @Query("SELECT s FROM UserSuggestion s WHERE s.user.id = :userId AND s.suggestedOn = :date ORDER BY s.matchScore DESC")
    List<UserSuggestion> findDailySuggestions(UUID userId, LocalDate date);

    List<UserSuggestion> findByUserIdAndSuggestedOn(UUID userId, LocalDate date);

    void deleteBySuggestedOnBefore(LocalDate date);  // For cleanup
}
