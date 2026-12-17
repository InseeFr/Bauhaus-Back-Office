package fr.insee.rmes.modules.classifications.correspondences.webservice.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.Correspondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociation;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociationSummary;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.PartialCorrespondence;
import org.springframework.boot.jackson.JacksonMixin;

@JacksonMixin({
    Correspondence.class,
    CorrespondenceAssociation.class,
    CorrespondenceAssociationSummary.class,
    PartialCorrespondence.class
})
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class CorrespondenceMixin {}
