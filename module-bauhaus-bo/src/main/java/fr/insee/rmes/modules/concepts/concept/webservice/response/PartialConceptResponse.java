package fr.insee.rmes.modules.concepts.concept.webservice.response;

import fr.insee.rmes.modules.commons.webservice.BaseResponse;
import fr.insee.rmes.modules.concepts.legacy.model.PartialConcept;

public class PartialConceptResponse extends BaseResponse<PartialConceptResponse, PartialConcept> {

    private PartialConceptResponse(PartialConcept domainObject) {
        super(domainObject);
    }

    public static PartialConceptResponse fromDomain(PartialConcept concept) {
        return new PartialConceptResponse(concept);
    }
}
