package fr.insee.rmes.modules.classifications.nomenclatures.domain.model;

public record PartialClassificationItem(
        String id, String labelLg1, String labelLg2, String parent, String altlabelLg1, String altlabelLg2) {}
