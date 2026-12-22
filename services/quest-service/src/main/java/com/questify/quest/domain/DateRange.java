package com.questify.quest.domain;

import java.time.LocalDate;
import java.util.Objects;

public record DateRange(LocalDate startDate, LocalDate endDate) {

    public DateRange {
        Objects.requireNonNull(startDate, "startDate is required");

        if (endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "endDate must not be before startDate");
        }
    }
}
