package com.questify.quest.application.port.out;

import com.questify.quest.domain.QuestCompleted;

public interface QuestCompletedOutbox {

    void append(QuestCompleted event);
}
