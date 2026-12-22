package com.questify.quest.application.port.out;

import com.questify.quest.domain.QuestInstance;
import java.util.Optional;
import java.util.UUID;

public interface QuestInstanceRepository {

    Optional<QuestInstance> findByIdAndUserIdForUpdate(UUID instanceId, UUID userId);

    void save(QuestInstance instance);
}
