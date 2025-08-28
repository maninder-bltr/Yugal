package com.yugalAI.yugal.service.scheduler;

import com.yugalAI.yugal.dto.ScoredCandidate;
import com.yugalAI.yugal.entity.User;
import com.yugalAI.yugal.entity.UserSuggestion;
import com.yugalAI.yugal.repository.UserRepository;
import com.yugalAI.yugal.repository.UserSuggestionRepository;
import com.yugalAI.yugal.service.SuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SuggestionsScheduler {

    private final UserRepository userRepository;
    private final UserSuggestionRepository userSuggestionRepository;
    private final SuggestionService suggestionService;

    @Value("${suggestions.daily.count:3}")
    private int dailyCount;

    @Value("${suggestions.guna.threshold:24}") // raw guna threshold
    private int gunaThreshold;

    @Scheduled(cron = "0 0 0 * * ?") // Daily at midnight
    public void run() {
        LocalDate today = LocalDate.now();

        // Cleanup old suggestions (retain only today's suggestions)
        userSuggestionRepository.deleteBySuggestedOnBefore(today.minusDays(1));

        // Fetch all users once
        List<User> users = userRepository.findAll();

        // Process each user for suggestions
        for (User user : users) {
            List<User> potentialMatches = users.stream()
                    .filter(u -> !u.getId().equals(user.getId()) && !suggestionService.isBlockedBy(user, u))
                    .filter(u -> suggestionService.genderFilter(user, u)
                            && suggestionService.ageFilter(user, u)
                            && suggestionService.locationFilter(user, u)
                            && suggestionService.culturalFilter(user, u))
                    .toList();

            if (potentialMatches.isEmpty()) {
                continue; // No matches to process for this user
            }

            // Score potential matches using parallel processing for efficiency
            List<ScoredCandidate> scoredCandidates = potentialMatches.parallelStream()
                    .map(match -> {
                        try {
                            return suggestionService.scoreCandidate(user, match);
                        } catch (Exception e) {
                            System.err.println("Error scoring candidate: " + e.getMessage());
                            return null; // Skip candidates with scoring errors
                        }
                    })
                    .filter(Objects::nonNull) // Remove null results from failed scoring
                    .toList();

            // Sort all scored candidates by composite score in descending order
            List<ScoredCandidate> sortedCandidates = scoredCandidates.stream()
                    .sorted(Comparator.comparingDouble(ScoredCandidate::getCompositeScore).reversed())
                    .toList();

            // Filter for top candidates meeting Guna threshold
            List<ScoredCandidate> topCandidates = sortedCandidates.stream()
                    .filter(sc -> sc.getRawGuna() >= gunaThreshold)
                    .limit(dailyCount) // Top N candidates above Guna threshold
                    .collect(Collectors.toList());

            // Fallback: If insufficient candidates meet the threshold, pick top N regardless
            if (topCandidates.size() < dailyCount) {
                topCandidates = sortedCandidates.stream()
                        .limit(dailyCount)
                        .toList();
            }

            // Convert to UserSuggestion objects and persist
            List<UserSuggestion> suggestions = topCandidates.stream()
                    .map(sc -> UserSuggestion.builder()
                            .user(user)
                            .suggestedOn(today)
                            .suggestedUser(sc.getCandidate())
                            .matchScore(sc.getCompositeScore())
                            .astroScore((double) sc.getRawGuna())
                            .cultureScore(sc.getCultureScore())
                            .geoScore(sc.getGeoScore())
                            .interestScore(sc.getPrefScore())
                            .build())
                    .toList();

            // Save all suggestions in bulk to reduce database calls
            if (!suggestions.isEmpty()) {
                userSuggestionRepository.saveAll(suggestions);
            }
            // Notify user
            // notificationService.notifyUser(user, suggestions);
        }
    }
}
