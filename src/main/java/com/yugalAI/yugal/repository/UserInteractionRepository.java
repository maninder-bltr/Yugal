package com.yugalAI.yugal.repository;

import com.yugalAI.yugal.entity.UserInteraction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface UserInteractionRepository extends JpaRepository<UserInteraction, UUID> {
    List<UserInteraction> findByUserId(UUID userId);

    @Query("select ui.interactedUser.id from UserInteraction ui where ui.user.id = :userId and ui.interactionType = 'BLOCK'")
    Set<UUID> findBlockedByUser(UUID userId);

    @Query("select ui.interactedUser.id from UserInteraction ui where ui.user.id = :userId and ui.timestamp > :since")
    List<UUID> findInteractedSince(UUID userId, OffsetDateTime since);

    @Query("select ui from UserInteraction ui where ui.user.id = :userId and ui.interactedUser.id = :targetId order by ui.timestamp desc")
    List<UserInteraction> findRecentBetween(UUID userId, UUID targetId);
}
