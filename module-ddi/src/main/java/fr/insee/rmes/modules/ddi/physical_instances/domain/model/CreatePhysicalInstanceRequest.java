package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

public record CreatePhysicalInstanceRequest(
        String physicalInstanceLabel,
        String dataRelationshipLabel,
        String logicalRecordLabel,
        String studyUnitId,
        String studyUnitAgency,
        String groupId,
        String groupAgency,
        String physicalInstanceDescription) {
    public CreatePhysicalInstanceRequest(
            String physicalInstanceLabel,
            String dataRelationshipLabel,
            String logicalRecordLabel,
            String studyUnitId,
            String studyUnitAgency,
            String groupId,
            String groupAgency) {
        this(
                physicalInstanceLabel,
                dataRelationshipLabel,
                logicalRecordLabel,
                studyUnitId,
                studyUnitAgency,
                groupId,
                groupAgency,
                null);
    }
}
