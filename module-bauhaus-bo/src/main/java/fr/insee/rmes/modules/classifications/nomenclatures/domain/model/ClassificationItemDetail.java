package fr.insee.rmes.modules.classifications.nomenclatures.domain.model;

import java.util.List;

public record ClassificationItemDetail(
        String classificationId,
        String itemId,
        String prefLabelLg1,
        String prefLabelLg2,
        String validationState,
        String isValidated,
        String broaderLg1,
        String broaderLg2,
        String idBroader,
        String conceptVersion,
        String altLabelLg1,
        String altLabelLg2,
        String broaderURI,
        List<ClassificationItemAltLabel> altLabels) {

    public ClassificationItemDetail withAltLabels(List<ClassificationItemAltLabel> altLabels) {
        return new ClassificationItemDetail(
                classificationId,
                itemId,
                prefLabelLg1,
                prefLabelLg2,
                validationState,
                isValidated,
                broaderLg1,
                broaderLg2,
                idBroader,
                conceptVersion,
                altLabelLg1,
                altLabelLg2,
                broaderURI,
                altLabels);
    }
}
