package com.questify.quest.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Defines a quest independently of its scheduled instances.
 * This initial implementation supports one-time quests only.
 */
public final class QuestTemplate {

    private final UUID id;
    private final UUID userId;
    private final String title;
    private final Difficulty difficulty;
    private final UUID categoryId;
    private final RecurrenceRule recurrenceRule;
    private final DateRange dateRange;
    private final boolean active;

    public QuestTemplate(
            UUID id,
            UUID userId,
            String title,
            Difficulty difficulty,
            UUID categoryId,
            LocalDate scheduledDate
    ) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.userId = Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(title, "title is required");
        if (title.isBlank() || title.codePointCount(0, title.length()) > 200) {
            throw new IllegalArgumentException(
                    "title must contain text and be at most 200 characters");
        }

        this.title = title;
        this.difficulty = Objects.requireNonNull(
                difficulty, "difficulty is required");
        this.categoryId = categoryId;
        this.recurrenceRule = RecurrenceRule.ONCE;
        this.dateRange = new DateRange(scheduledDate, null);
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public RecurrenceRule getRecurrenceRule() {
        return recurrenceRule;
    }

    public DateRange getDateRange() {
        return dateRange;
    }

    public boolean isActive() {
        return active;
    }
}
