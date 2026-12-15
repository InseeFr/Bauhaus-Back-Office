package fr.insee.rmes.modules.operations.legacy.services.famopeserind_utils;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.configuration.swagger.model.IdLabelTwoLangs;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.queries.OperationQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import fr.insee.rmes.utils.IdGenerator;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OperationsObjectMapper extends RdfService {

    static final Logger logger = LoggerFactory.getLogger(OperationsObjectMapper.class);

    private final OperationQueries operationQueries;

    private final BauhausIriFactory iriFactory;

    public OperationsObjectMapper(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            OperationQueries operationQueries,
            BauhausIriFactory iriFactory) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.iriFactory = iriFactory;
        this.operationQueries = operationQueries;
    }

    public String createId() throws RmesException {
        logger.info("Generate famOpeSer id");
        JSONObject json = repoGestion.getResponseAsObject(operationQueries.lastId());
        logger.debug("JSON for famOpeSer id : {}", json);
        if (json.isEmpty()) {
            return "1000";
        }
        String id = json.getString(Constants.ID);
        if (id.equals(Constants.UNDEFINED)) {
            return "1000";
        }
        return "s" + (Integer.parseInt(id) + 1);
    }

    public boolean checkIfObjectExists(ObjectType type, String id) throws RmesException {
        return repoGestion.getResponseAsBoolean(operationQueries.checkIfFamOpeSerExists(
                iriFactory.objectIri(type, id).toString()));
    }

    public IdLabelTwoLangs buildIdLabelTwoLangsFromJson(JSONObject jsonFamOpeSer) {
        IdLabelTwoLangs idLabelTwoLangs = new IdLabelTwoLangs();
        idLabelTwoLangs.setId(jsonFamOpeSer.getString(Constants.ID));
        if (jsonFamOpeSer.has(Constants.LABEL_LG1)) {
            idLabelTwoLangs.setLabelLg1(jsonFamOpeSer.getString(Constants.LABEL_LG1));
        }
        if (jsonFamOpeSer.has(Constants.LABEL_LG2)) {
            idLabelTwoLangs.setLabelLg2(jsonFamOpeSer.getString(Constants.LABEL_LG2));
        }
        if (jsonFamOpeSer.has(Constants.CREATORS)) {
            List<String> stringList = JSONUtils.streamValues(jsonFamOpeSer.getJSONArray(Constants.CREATORS))
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .toList();
            idLabelTwoLangs.setCreators(stringList);
        }
        return idLabelTwoLangs;
    }

    public List<String> buildStringListFromJson(JSONArray items) {
        return JSONUtils.jsonArrayToList(items);
    }

    public List<Object> buildObjectListFromJson(JSONArray items, String className) {
        List<Object> result = new ArrayList<>();
        Class<?> cls;
        try {
            cls = Class.forName(className);
            for (int i = 0; i < items.length(); i++) {
                Object item = Deserializer.deserializeJSONObject(items.getJSONObject(i), cls);
                result.add(item);
            }
        } catch (ClassNotFoundException | RmesException e) {
            logger.error("JsonArray cannot be parsed to this class: ".concat(e.getMessage()));
        }
        return result;
    }

    public void fixOrganizationsNames(JSONObject series) {
        if (series.has(Constants.PUBLISHER)) {
            series.put(Constants.PUBLISHERS, series.get(Constants.PUBLISHER));
            series.remove(Constants.PUBLISHER);
        }
        if (series.has(Constants.CONTRIBUTOR)) {
            series.put(Constants.CONTRIBUTORS, series.get(Constants.CONTRIBUTOR));
            series.remove(Constants.CONTRIBUTOR);
        }
        if (series.has(Constants.DATA_COLLECTOR)) {
            series.put(Constants.DATA_COLLECTORS, series.get(Constants.DATA_COLLECTOR));
            series.remove(Constants.DATA_COLLECTOR);
        }
    }
}
