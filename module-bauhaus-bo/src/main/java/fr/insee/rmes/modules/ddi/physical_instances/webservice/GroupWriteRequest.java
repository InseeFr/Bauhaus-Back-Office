package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import com.fasterxml.jackson.annotation.JsonProperty;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record GroupWriteRequest(
        @JsonProperty("$type") String type,
        @JsonProperty("VersionDate") CogsDate versionDate,
        @JsonProperty("URN") String urn,

        @JsonProperty("Agency") @NotBlank(message = "Agency is required")
        String agency,

        @JsonProperty("ID") @NotBlank(message = "ID is required")
        String id,

        @JsonProperty("Version")
        @NotNull(message = "Version is required")
        @Pattern(regexp = "\\d+", message = "Version must be an integer")
        String version,

        @JsonProperty("VersionResponsibility") String versionResponsibility,
        @JsonProperty("Citation") Citation citation,
        @JsonProperty("StudyUnitReference") List<Reference> studyUnitReference,
        List<String> seriesIris,
        String typeOfGroup,
        @JsonProperty("LogicalProductReference") List<Reference> logicalProductReference) {

    Ddi4Group toDomain() {
        return new Ddi4Group(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                versionResponsibility,
                citation,
                studyUnitReference,
                seriesIris,
                typeOfGroup,
                logicalProductReference);
    }
}
