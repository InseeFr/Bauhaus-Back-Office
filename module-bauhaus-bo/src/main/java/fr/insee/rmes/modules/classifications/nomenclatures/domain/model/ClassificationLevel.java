package fr.insee.rmes.modules.classifications.nomenclatures.domain.model;

public record ClassificationLevel(
        String classificationId,
        String levelId,
        String prefLabelLg1,
        String prefLabelLg2,
        String depth,
        String notation,
        String notationPattern,
        String broaderLg1,
        String broaderLg2,
        String idBroader,
        String narrowerLg1,
        String narrowerLg2,
        String idNarrower) {}
