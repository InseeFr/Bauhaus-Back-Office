package fr.insee.rmes.modules.classifications.families.webservice.response;

import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.modules.commons.webservice.BaseResponse;

public class PartialClassificationFamilyResponse
        extends BaseResponse<PartialClassificationFamilyResponse, PartialClassificationFamily> {

    private PartialClassificationFamilyResponse(PartialClassificationFamily domainObject) {
        super(domainObject);
    }

    public static PartialClassificationFamilyResponse fromDomain(PartialClassificationFamily family) {
        return new PartialClassificationFamilyResponse(family);
    }
}
