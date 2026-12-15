package fr.insee.rmes.modules.operations.indicators.webservice;

import fr.insee.rmes.modules.commons.webservice.BaseResponse;
import fr.insee.rmes.modules.operations.legacy.model.PartialOperationIndicator;

public class PartialOperationIndicatorResponse
        extends BaseResponse<PartialOperationIndicatorResponse, PartialOperationIndicator> {

    private PartialOperationIndicatorResponse(PartialOperationIndicator domainObject) {
        super(domainObject);
    }

    public static PartialOperationIndicatorResponse fromDomain(PartialOperationIndicator indicator) {
        return new PartialOperationIndicatorResponse(indicator);
    }
}
