package fr.insee.rmes.modules.classifications.correspondences.domain.model;

public record CorrespondenceAssociation(
        String correspondenceId,
        String associationId,
        String labelLg1,
        String labelLg2,
        String scopeNoteLg1,
        String scopeNoteLg2,
        String sourceClassId,
        String sourceClassAltLabelLg1,
        String sourceClassAltLabelLg2,
        String targetClassId,
        String targetClassAltLabelLg1,
        String targetClassAltLabelLg2,
        String sourceItemId,
        String sourceItemLabelLg1,
        String sourceItemLabelLg2,
        String targetItemId,
        String targetItemLabelLg1,
        String targetItemLabelLg2) {}
