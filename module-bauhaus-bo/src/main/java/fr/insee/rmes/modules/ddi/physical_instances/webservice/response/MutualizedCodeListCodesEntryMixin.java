package fr.insee.rmes.modules.ddi.physical_instances.webservice.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import org.springframework.boot.jackson.JacksonMixin;

@JacksonMixin(MutualizedCodeListCodes.Entry.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class MutualizedCodeListCodesEntryMixin {}
