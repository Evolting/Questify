package com.questify.quest.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestInstanceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    private QuestInstance newPendingInstance(LocalDate scheduledDate, Difficulty difficulty) {
        return new QuestInstance(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                scheduledDate,
                difficulty);
    }

    @Test
    void newInstance_isPendingWithoutRewards() {
        QuestInstance quest = newPendingInstance(TODAY, Difficulty.MEDIUM);

        assertThat(quest.getStatus()).isEqualTo(InstanceStatus.PENDING);
        assertThat(quest.getXpAwarded()).isNull();
        assertThat(quest.getGoldAwarded()).isNull();
        assertThat(quest.getCompletedAt()).isNull();
    }

    @Test
    void completingMediumQuestOnScheduledDate_awardsXpAndGold() {
        QuestInstance quest = newPendingInstance(TODAY, Difficulty.MEDIUM);

        quest.complete(TODAY, NOW);

        assertThat(quest.getStatus()).isEqualTo(InstanceStatus.COMPLETED);
        assertThat(quest.getXpAwarded()).isEqualTo(30);
        assertThat(quest.getGoldAwarded()).isEqualTo(5);
        assertThat(quest.getCompletedAt()).isEqualTo(NOW);
    }

    @Test
    void completingWhenScheduledDateIsNotToday_isRejectedAndStateUnchanged() {
        LocalDate yesterday = TODAY.minusDays(1);
        QuestInstance quest = newPendingInstance(yesterday, Difficulty.MEDIUM);

        assertThatThrownBy(() -> quest.complete(TODAY, NOW))
                .isInstanceOf(IllegalStateException.class);

        assertThat(quest.getStatus()).isEqualTo(InstanceStatus.PENDING);
        assertThat(quest.getXpAwarded()).isNull();
        assertThat(quest.getGoldAwarded()).isNull();
        assertThat(quest.getCompletedAt()).isNull();
    }

    @Test
    void completingASecondTime_isRejectedAndFirstRewardKept() {
        QuestInstance quest = newPendingInstance(TODAY, Difficulty.MEDIUM);
        quest.complete(TODAY, NOW);

        Instant later = NOW.plusSeconds(60);
        assertThatThrownBy(() -> quest.complete(TODAY, later))
                .isInstanceOf(IllegalStateException.class);

        assertThat(quest.getStatus()).isEqualTo(InstanceStatus.COMPLETED);
        assertThat(quest.getXpAwarded()).isEqualTo(30);
        assertThat(quest.getGoldAwarded()).isEqualTo(5);
        assertThat(quest.getCompletedAt()).isEqualTo(NOW);
    }
}
