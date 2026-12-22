package com.questify.quest.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.questify.quest.application.port.out.QuestCompletedOutbox;
import com.questify.quest.application.port.out.QuestInstanceRepository;
import com.questify.quest.application.port.out.TimeProvider;
import com.questify.quest.domain.Difficulty;
import com.questify.quest.domain.InstanceStatus;
import com.questify.quest.domain.QuestCompleted;
import com.questify.quest.domain.QuestInstance;
import java.time.Instant;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CompleteQuestServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final LocalDate TODAY_LOCAL = LocalDate.of(2026, 12, 23);

    private final QuestInstanceRepository instanceRepository = mock(QuestInstanceRepository.class);
    private final QuestCompletedOutbox outbox = mock(QuestCompletedOutbox.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final CompleteQuestService service = new CompleteQuestService(instanceRepository, outbox, timeProvider);

    @Test
    void completesOwnedInstanceAndAppendsOneOutboxEvent() {
        UUID userId = UUID.randomUUID();
        QuestInstance instance = pendingInstance(userId, TODAY_LOCAL);
        when(instanceRepository.findByIdAndUserIdForUpdate(instance.getId(), userId))
                .thenReturn(Optional.of(instance));
        when(timeProvider.now()).thenReturn(NOW);
        when(timeProvider.localDateFor(userId, NOW)).thenReturn(TODAY_LOCAL);

        CompleteQuestUseCase.Result result = service.complete(
                new CompleteQuestUseCase.Command(instance.getId(), userId));

        verify(instanceRepository).save(instance);
        ArgumentCaptor<QuestCompleted> eventCaptor = ArgumentCaptor.forClass(QuestCompleted.class);
        verify(outbox).append(eventCaptor.capture());
        QuestCompleted event = eventCaptor.getValue();
        assertThat(event.eventId()).isNotNull();
        assertThat(event.instanceId()).isEqualTo(instance.getId());
        assertThat(event.userId()).isEqualTo(userId);
        assertThat(event.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(event.xp()).isEqualTo(30);
        assertThat(event.gold()).isEqualTo(5);
        assertThat(event.completedAt()).isEqualTo(NOW);
        assertThat(result.status()).isEqualTo(InstanceStatus.COMPLETED);
        assertThat(result.xpAwarded()).isEqualTo(30);
        assertThat(result.goldAwarded()).isEqualTo(5);
    }

    @Test
    void repeatedCompletionReturnsSavedResultWithoutAnotherEvent() {
        UUID userId = UUID.randomUUID();
        QuestInstance instance = pendingInstance(userId, TODAY_LOCAL);
        instance.complete(TODAY_LOCAL, NOW);
        when(instanceRepository.findByIdAndUserIdForUpdate(instance.getId(), userId))
                .thenReturn(Optional.of(instance));

        CompleteQuestUseCase.Result result = service.complete(
                new CompleteQuestUseCase.Command(instance.getId(), userId));

        assertThat(result.completedAt()).isEqualTo(NOW);
        assertThat(result.status()).isEqualTo(InstanceStatus.COMPLETED);
        verify(instanceRepository, never()).save(any());
        verifyNoInteractions(outbox, timeProvider);
    }

    @Test
    void pastInstanceIsRejectedWithoutPersistenceOrEvent() {
        UUID userId = UUID.randomUUID();
        QuestInstance instance = pendingInstance(userId, TODAY_LOCAL.minusDays(1));
        when(instanceRepository.findByIdAndUserIdForUpdate(instance.getId(), userId))
                .thenReturn(Optional.of(instance));
        when(timeProvider.now()).thenReturn(NOW);
        when(timeProvider.localDateFor(userId, NOW)).thenReturn(TODAY_LOCAL);

        assertThatThrownBy(() -> service.complete(
                new CompleteQuestUseCase.Command(instance.getId(), userId)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(instance.getStatus()).isEqualTo(InstanceStatus.PENDING);
        verify(instanceRepository, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void missingOrUnownedInstanceIsNotCompleted() {
        UUID userId = UUID.randomUUID();
        UUID instanceId = UUID.randomUUID();
        when(instanceRepository.findByIdAndUserIdForUpdate(instanceId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.complete(
                new CompleteQuestUseCase.Command(instanceId, userId)))
                .isInstanceOf(NoSuchElementException.class);
        verifyNoInteractions(outbox, timeProvider);
    }

    private static QuestInstance pendingInstance(UUID userId, LocalDate scheduledDate) {
        return new QuestInstance(
                UUID.randomUUID(), UUID.randomUUID(), userId, scheduledDate, Difficulty.MEDIUM);
    }
}
