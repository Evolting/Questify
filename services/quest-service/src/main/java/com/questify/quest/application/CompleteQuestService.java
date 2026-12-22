package com.questify.quest.application;

import com.questify.quest.application.port.out.QuestCompletedOutbox;
import com.questify.quest.application.port.out.QuestInstanceRepository;
import com.questify.quest.application.port.out.TimeProvider;
import com.questify.quest.domain.InstanceStatus;
import com.questify.quest.domain.QuestCompleted;
import com.questify.quest.domain.QuestInstance;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

public final class CompleteQuestService implements CompleteQuestUseCase {

    private final QuestInstanceRepository instanceRepository;
    private final QuestCompletedOutbox outbox;
    private final TimeProvider timeProvider;

    public CompleteQuestService(
            QuestInstanceRepository instanceRepository,
            QuestCompletedOutbox outbox,
            TimeProvider timeProvider
    ) {
        this.instanceRepository = Objects.requireNonNull(instanceRepository);
        this.outbox = Objects.requireNonNull(outbox);
        this.timeProvider = Objects.requireNonNull(timeProvider);
    }

    @Override
    public Result complete(Command command) {
        Objects.requireNonNull(command, "command is required");
        UUID instanceId = Objects.requireNonNull(command.instanceId(), "instanceId is required");
        UUID userId = Objects.requireNonNull(command.userId(), "userId is required");

        QuestInstance instance = instanceRepository.findByIdAndUserIdForUpdate(instanceId, userId)
                .orElseThrow(() -> new NoSuchElementException("Quest instance not found"));

        if (instance.getStatus() == InstanceStatus.COMPLETED) {
            return resultOf(instance);
        }

        Instant now = timeProvider.now();
        instance.complete(timeProvider.localDateFor(userId, now), now);

        instanceRepository.save(instance);
        outbox.append(new QuestCompleted(
                UUID.randomUUID(),
                instance.getId(),
                instance.getUserId(),
                instance.getDifficultySnapshot(),
                instance.getXpAwarded(),
                instance.getGoldAwarded(),
                instance.getCompletedAt()));

        return resultOf(instance);
    }

    private static Result resultOf(QuestInstance instance) {
        return new Result(
                instance.getId(),
                instance.getStatus(),
                instance.getXpAwarded(),
                instance.getGoldAwarded(),
                instance.getCompletedAt());
    }
}
