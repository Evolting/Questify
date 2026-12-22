package com.questify.quest.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class QuestInstance {

    private final UUID id;
    private final UUID templateId;
    private final UUID userId;
    private final LocalDate scheduledDate;
    private final Difficulty difficultySnapshot;

    private InstanceStatus status;
    private Integer xpAwarded;
    private Integer goldAwarded;
    private Instant completedAt;

    public QuestInstance(
            UUID id,
            UUID templateId,
            UUID userId,
            LocalDate scheduledDate,
            Difficulty difficultySnapshot
    ) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.templateId = Objects.requireNonNull(
                templateId, "templateId is required");
        this.userId = Objects.requireNonNull(
                userId, "userId is required");
        this.scheduledDate = Objects.requireNonNull(
                scheduledDate, "scheduledDate is required");
        this.difficultySnapshot = Objects.requireNonNull(
                difficultySnapshot, "difficultySnapshot is required");

        this.status = InstanceStatus.PENDING;
    }

    public void complete(LocalDate todayLocal, Instant now) {
        Objects.requireNonNull(todayLocal, "todayLocal is required");
        Objects.requireNonNull(now, "now is required");

        if (status != InstanceStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending quest instances can be completed");
        }

        if (!scheduledDate.equals(todayLocal)) {
            throw new IllegalStateException(
                    "Only today's quest instances can be completed");
        }

        this.xpAwarded = difficultySnapshot.xp();
        this.goldAwarded = difficultySnapshot.gold();
        this.completedAt = now;
        this.status = InstanceStatus.COMPLETED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTemplateId() {
        return templateId;
    }

    public UUID getUserId() {
        return userId;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public Difficulty getDifficultySnapshot() {
        return difficultySnapshot;
    }

    public InstanceStatus getStatus() {
        return status;
    }

    public Integer getXpAwarded() {
        return xpAwarded;
    }

    public Integer getGoldAwarded() {
        return goldAwarded;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
