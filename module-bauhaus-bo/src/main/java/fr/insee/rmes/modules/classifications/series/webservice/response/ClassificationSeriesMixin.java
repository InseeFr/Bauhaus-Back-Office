package fr.insee.rmes.modules.classifications.series.webservice.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import org.springframework.boot.jackson.JacksonMixin;

@JacksonMixin({ClassificationSeries.class, ClassificationSeriesMember.class, PartialClassificationSeries.class})
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class ClassificationSeriesMixin {}
