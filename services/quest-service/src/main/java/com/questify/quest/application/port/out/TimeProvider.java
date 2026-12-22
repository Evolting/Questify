package com.questify.quest.application.port.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public interface TimeProvider {

    Instant now();

    LocalDate localDateFor(UUID userId, Instant instant);
}
