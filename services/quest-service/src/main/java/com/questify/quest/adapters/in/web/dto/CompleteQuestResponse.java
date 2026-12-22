package com.questify.quest.adapters.in.web.dto;

import java.time.Instant;
import java.util.UUID;

public record CompleteQuestResponse(
        UUID instanceId,
        String status,
        int xpAwarded,
        int goldAwarded,
        Instant completedAt
) {
}
