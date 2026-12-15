package fr.insee.rmes.modules.operations.legacy.services;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.operations.indicators.domain.model.commands.IndicatorCommand;
import fr.insee.rmes.modules.operations.legacy.model.*;
import fr.insee.rmes.modules.operations.operations.domain.model.commands.OperationCommand;
import fr.insee.rmes.modules.operations.series.domain.model.Series;
import fr.insee.rmes.modules.operations.series.domain.model.commands.SeriesCommand;
import java.util.List;

public interface OperationsService {

    /******************************************************************************************
     * SERIES
     * *******************************************************************************************/
    List<PartialOperationSeries> getSeries() throws RmesException;

    String getSeriesForSearch() throws RmesException;

    Series getSeriesByID(String id) throws RmesException;

    String getSeriesJsonByID(String id) throws RmesException;

    String getSeriesWithSims() throws RmesException;

    String getSeriesWithStamp() throws RmesException;

    void setSeries(String id, SeriesCommand command) throws RmesException;

    String createSeries(SeriesCommand command) throws RmesException;

    void setSeriesValidation(String body) throws RmesException;

    String getSeriesForSearchWithStamp(String stamp) throws RmesException;

    /******************************************************************************************
     * OPERATIONS
     * *******************************************************************************************/
    List<PartialOperation> getOperations() throws RmesException;

    Operation getOperationById(String id) throws RmesException;

    String getOperationsWithoutReport(String id) throws RmesException;

    String getOperationsWithReport(String id) throws RmesException;

    void setOperation(String id, OperationCommand command) throws RmesException;

    String createOperation(OperationCommand command) throws RmesException;

    void setOperationValidation(String body) throws RmesException;

    /******************************************************************************************
     * INDICATORS
     * *******************************************************************************************/
    List<PartialOperationIndicator> getIndicators() throws RmesException;

    String getIndicatorsWithSims() throws RmesException;

    String getIndicatorJsonByID(String id) throws RmesException;

    Indicator getIndicatorById(String id) throws RmesException;

    /**
     * CREATE
     */
    String setIndicator(IndicatorCommand command) throws RmesException;

    /**
     * UPDATE
     */
    void setIndicator(String id, IndicatorCommand command) throws RmesException;

    /**
     * PUBLISH
     */
    void validateIndicator(String body) throws RmesException;
}
