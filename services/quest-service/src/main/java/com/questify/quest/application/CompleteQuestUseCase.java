package com.questify.quest.application;

import com.questify.quest.domain.InstanceStatus;
import java.time.Instant;
import java.util.UUID;

public interface CompleteQuestUseCase {

    Result complete(Command command);

    record Command(UUID instanceId, UUID userId) {
    }

    record Result(
            UUID instanceId,
            InstanceStatus status,
            int xpAwarded,
            int goldAwarded,
            Instant completedAt
    ) {
    }
}
