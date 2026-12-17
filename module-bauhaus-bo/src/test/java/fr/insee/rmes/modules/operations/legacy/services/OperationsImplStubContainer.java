package fr.insee.rmes.modules.operations.legacy.services;

import fr.insee.rmes.graphdb.RdfConnectionDetails;
import fr.insee.rmes.graphdb.RepositoryInitiator;
import fr.insee.rmes.graphdb.RepositoryUtils;
import fr.insee.rmes.rdf_utils.RepositoryGestion;

public class OperationsImplStubContainer extends OperationsImpl {

    public OperationsImplStubContainer(RdfConnectionDetails rdfGestionConectionDetails) {
        super(
                new RepositoryGestion(
                        rdfGestionConectionDetails, new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED)),
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }
}
