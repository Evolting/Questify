package com.questify.quest.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.questify.quest.application.port.out.QuestInstanceRepository;
import com.questify.quest.application.port.out.QuestTemplateRepository;
import com.questify.quest.domain.Difficulty;
import com.questify.quest.domain.InstanceStatus;
import com.questify.quest.domain.QuestInstance;
import com.questify.quest.domain.QuestTemplate;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CreateQuestServiceTest {

    private final QuestTemplateRepository templateRepository = mock(QuestTemplateRepository.class);
    private final QuestInstanceRepository instanceRepository = mock(QuestInstanceRepository.class);
    private final CreateQuestService service = new CreateQuestService(templateRepository, instanceRepository);

    @Test
    void createsOnePendingInstanceForAnOnceTemplate() {
        UUID userId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        LocalDate scheduledDate = LocalDate.of(2026, 12, 23);

        CreateQuestUseCase.Result result = service.create(new CreateQuestUseCase.Command(
                userId, "Study Java", Difficulty.MEDIUM, categoryId, scheduledDate));

        ArgumentCaptor<QuestTemplate> templateCaptor = ArgumentCaptor.forClass(QuestTemplate.class);
        ArgumentCaptor<QuestInstance> instanceCaptor = ArgumentCaptor.forClass(QuestInstance.class);
        verify(templateRepository).save(templateCaptor.capture());
        verify(instanceRepository).save(instanceCaptor.capture());

        QuestTemplate template = templateCaptor.getValue();
        QuestInstance instance = instanceCaptor.getValue();
        assertThat(template.getRecurrenceRule().name()).isEqualTo("ONCE");
        assertThat(template.getDateRange().startDate()).isEqualTo(scheduledDate);
        assertThat(instance.getTemplateId()).isEqualTo(template.getId());
        assertThat(instance.getUserId()).isEqualTo(userId);
        assertThat(instance.getScheduledDate()).isEqualTo(scheduledDate);
        assertThat(instance.getStatus()).isEqualTo(InstanceStatus.PENDING);
        assertThat(result.templateId()).isEqualTo(template.getId());
        assertThat(result.instanceId()).isEqualTo(instance.getId());
        assertThat(result.categoryId()).isEqualTo(categoryId);
    }

    @Test
    void invalidTitleDoesNotStartPersistence() {
        CreateQuestUseCase.Command command = new CreateQuestUseCase.Command(
                UUID.randomUUID(), " ", Difficulty.EASY, null, LocalDate.of(2026, 12, 23));

        assertThatThrownBy(() -> service.create(command))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(templateRepository, instanceRepository);
    }
}
