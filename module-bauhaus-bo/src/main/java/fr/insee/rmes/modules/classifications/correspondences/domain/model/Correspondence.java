package fr.insee.rmes.modules.classifications.correspondences.domain.model;

public record Correspondence(
        String id,
        String labelLg1,
        String labelLg2,
        String descriptionLg1,
        String descriptionLg2,
        String idFirstClass,
        String firstClassLabelLg1,
        String firstClassLabelLg2,
        String firstAltLabelLg1,
        String firstAltLabelLg2,
        String idSecondClass,
        String secondClassLabelLg1,
        String secondClassLabelLg2,
        String secondAltLabelLg1,
        String secondAltLabelLg2) {}
