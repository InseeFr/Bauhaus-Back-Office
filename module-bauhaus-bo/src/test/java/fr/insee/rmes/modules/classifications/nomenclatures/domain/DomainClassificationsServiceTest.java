package fr.insee.rmes.modules.classifications.nomenclatures.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationAlreadyPublishedException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationsRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DomainClassificationsServiceTest {

    @Mock
    ClassificationsRepository repository;

    @InjectMocks
    DomainClassificationsService service;

    @Test
    void publishing_an_unknown_classification_is_rejected() throws RmesException {
        when(repository.exists("naf2025")).thenReturn(false);

        assertThatThrownBy(() -> service.publishClassification("naf2025"))
                .isInstanceOf(ClassificationNotFoundException.class);
        verify(repository, never()).publish(any());
    }

    @Test
    void publishing_an_already_published_classification_is_rejected() throws RmesException {
        when(repository.exists("naf2025")).thenReturn(true);
        when(repository.getValidationStatus("naf2025")).thenReturn(ValidationStatus.VALIDATED);

        assertThatThrownBy(() -> service.publishClassification("naf2025"))
                .isInstanceOf(ClassificationAlreadyPublishedException.class);
        verify(repository, never()).publish(any());
    }

    @Test
    void publishing_a_modified_classification_publishes_it() throws Exception {
        when(repository.exists("naf2025")).thenReturn(true);
        when(repository.getValidationStatus("naf2025")).thenReturn(ValidationStatus.MODIFIED);

        service.publishClassification("naf2025");

        verify(repository).publish("naf2025");
    }
}
