package fr.insee.rmes.modules.classifications.series.domain.model;

public record ClassificationSeries(
        String id,
        String prefLabelLg1,
        String prefLabelLg2,
        String altLabelLg1,
        String altLabelLg2,
        String scopeNoteLg1,
        String scopeNoteLg2,
        String subject,
        String publishers,
        String covers,
        String familyLg1,
        String familyLg2,
        String idFamily) {}
