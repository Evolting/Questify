package com.questify.quest.adapters.in.web.dto;

import java.time.LocalDate;
import java.util.UUID;

public record CreateQuestResponse(
        UUID templateId,
        UUID instanceId,
        String title,
        String difficulty,
        UUID categoryId,
        LocalDate scheduledDate,
        String status
) {
}
