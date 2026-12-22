package com.questify.quest.adapters.in.web.dto;

import java.time.LocalDate;
import java.util.UUID;

public record CreateQuestRequest(
        String title,
        String difficulty,
        UUID categoryId,
        LocalDate scheduledDate
) {
}
