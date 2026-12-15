package fr.insee.rmes.modules.operations.operations.webservice;

import fr.insee.rmes.modules.commons.webservice.BaseResponse;
import fr.insee.rmes.modules.operations.legacy.model.PartialOperation;

public class PartialOperationResponse extends BaseResponse<PartialOperationResponse, PartialOperation> {

    private PartialOperationResponse(PartialOperation domainObject) {
        super(domainObject);
    }

    public static PartialOperationResponse fromDomain(PartialOperation operation) {
        return new PartialOperationResponse(operation);
    }
}
