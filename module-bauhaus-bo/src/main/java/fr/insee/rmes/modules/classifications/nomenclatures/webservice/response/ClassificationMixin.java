package fr.insee.rmes.modules.classifications.nomenclatures.webservice.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemAltLabel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemNotes;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevelMember;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import org.springframework.boot.jackson.JacksonMixin;

@JacksonMixin({
    ClassificationDetail.class,
    ClassificationItemAltLabel.class,
    ClassificationItemDetail.class,
    ClassificationItemNotes.class,
    ClassificationLevel.class,
    ClassificationLevelMember.class,
    Narrower.class,
    PartialClassification.class,
    PartialClassificationItem.class,
    PartialClassificationLevel.class
})
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class ClassificationMixin {}
