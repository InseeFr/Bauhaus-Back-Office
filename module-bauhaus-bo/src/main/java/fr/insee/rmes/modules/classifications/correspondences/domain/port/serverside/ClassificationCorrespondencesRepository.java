package fr.insee.rmes.modules.classifications.correspondences.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.Correspondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociation;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociationSummary;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.PartialCorrespondence;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface ClassificationCorrespondencesRepository {
    List<PartialCorrespondence> getCorrespondences() throws RmesException;

    Correspondence getCorrespondence(String id) throws RmesException;

    List<CorrespondenceAssociationSummary> getCorrespondenceAssociations(String id) throws RmesException;

    CorrespondenceAssociation getCorrespondenceAssociation(String correspondenceId, String associationId)
            throws RmesException;
}
