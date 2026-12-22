package com.questify.quest.application;

import com.questify.quest.application.port.out.QuestInstanceRepository;
import com.questify.quest.application.port.out.QuestTemplateRepository;
import com.questify.quest.domain.QuestInstance;
import com.questify.quest.domain.QuestTemplate;
import java.util.Objects;
import java.util.UUID;

public final class CreateQuestService implements CreateQuestUseCase {

    private final QuestTemplateRepository templateRepository;
    private final QuestInstanceRepository instanceRepository;

    public CreateQuestService(
            QuestTemplateRepository templateRepository,
            QuestInstanceRepository instanceRepository
    ) {
        this.templateRepository = Objects.requireNonNull(templateRepository);
        this.instanceRepository = Objects.requireNonNull(instanceRepository);
    }

    @Override
    public Result create(Command command) {
        Objects.requireNonNull(command, "command is required");

        UUID templateId = UUID.randomUUID();
        UUID instanceId = UUID.randomUUID();
        QuestTemplate template = new QuestTemplate(
                templateId,
                command.userId(),
                command.title(),
                command.difficulty(),
                command.categoryId(),
                command.scheduledDate());
        QuestInstance instance = new QuestInstance(
                instanceId,
                templateId,
                command.userId(),
                command.scheduledDate(),
                command.difficulty());

        templateRepository.save(template);
        instanceRepository.save(instance);

        return new Result(
                templateId,
                instanceId,
                template.getTitle(),
                template.getDifficulty(),
                template.getCategoryId(),
                instance.getScheduledDate(),
                instance.getStatus());
    }
}
