package com.questify.quest.application;

import com.questify.quest.domain.Difficulty;
import com.questify.quest.domain.InstanceStatus;
import java.time.LocalDate;
import java.util.UUID;

public interface CreateQuestUseCase {

    Result create(Command command);

    record Command(
            UUID userId,
            String title,
            Difficulty difficulty,
            UUID categoryId,
            LocalDate scheduledDate
    ) {
    }

    record Result(
            UUID templateId,
            UUID instanceId,
            String title,
            Difficulty difficulty,
            UUID categoryId,
            LocalDate scheduledDate,
            InstanceStatus status
    ) {
    }
}
