package com.questify.quest.domain;

import java.time.Instant;
import java.util.UUID;

public record QuestCompleted(
        UUID eventId,
        UUID instanceId,
        UUID userId,
        Difficulty difficulty,
        int xp,
        int gold,
        Instant completedAt
) {
}
