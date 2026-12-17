package fr.insee.rmes.modules.datasets.legacy.services.datasets;

import fr.insee.rmes.graphdb.RdfConnectionDetails;
import fr.insee.rmes.graphdb.RepositoryInitiator;
import fr.insee.rmes.graphdb.RepositoryUtils;
import fr.insee.rmes.modules.datasets.legacy.services.distribution.DistributionServiceImpl;
import fr.insee.rmes.rdf_utils.RepositoryGestion;

public class DistributionServiceImplStubContainer extends DistributionServiceImpl {

    public DistributionServiceImplStubContainer(RdfConnectionDetails rdfGestionConectionDetails) {
        super(
                new RepositoryGestion(
                        rdfGestionConectionDetails, new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED)),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }
}
