package com.questify.quest.application.port.out;

import com.questify.quest.domain.QuestTemplate;

public interface QuestTemplateRepository {

    void save(QuestTemplate template);
}
