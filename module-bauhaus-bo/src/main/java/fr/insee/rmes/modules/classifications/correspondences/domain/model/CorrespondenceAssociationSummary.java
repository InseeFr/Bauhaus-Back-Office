package fr.insee.rmes.modules.classifications.correspondences.domain.model;

public record CorrespondenceAssociationSummary(
        String id,
        String sourceLabelLg1,
        String sourceLabelLg2,
        String sourceId,
        String targetLabelLg1,
        String targetLabelLg2,
        String targetId) {}
