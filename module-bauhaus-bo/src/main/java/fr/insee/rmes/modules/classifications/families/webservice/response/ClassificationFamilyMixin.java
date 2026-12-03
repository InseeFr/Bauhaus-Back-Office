package fr.insee.rmes.modules.classifications.families.webservice.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import org.springframework.boot.jackson.JacksonMixin;

@JacksonMixin({ClassificationFamily.class, ClassificationFamilyMember.class, PartialClassificationFamily.class})
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class ClassificationFamilyMixin {}
