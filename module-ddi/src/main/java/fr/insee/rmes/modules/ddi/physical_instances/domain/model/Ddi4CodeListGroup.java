package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Ddi4CodeListGroup(
        @JsonProperty("$type") String type,
        @JsonProperty("VersionDate") CogsDate versionDate,
        @JsonProperty("URN") String urn,
        @JsonProperty("Agency") String agency,
        @JsonProperty("ID") String id,
        @JsonProperty("Version") String version,
        @JsonProperty("TypeOfCodeListGroup") CodeValue typeOfCodeListGroup,
        @JsonProperty("CodeListGroupName") List<LangString> codeListGroupName,
        @JsonProperty("Label") List<LangString> label,
        @JsonProperty("CodeListReference") List<Reference> codeListReference,
        @JsonProperty("CodeListGroupReference") List<Reference> codeListGroupReference,
        @JsonProperty("IsOrdered") Boolean isOrdered,
        @JsonProperty("VersionResponsibility") String versionResponsibility)
        implements Ddi4VersionedItem {

    public static final String TYPE_NAME = "CodeListGroup";

    @Override
    public Ddi4CodeListGroup withVersionDate(CogsDate versionDate) {
        return new Ddi4CodeListGroup(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                typeOfCodeListGroup,
                codeListGroupName,
                label,
                codeListReference,
                codeListGroupReference,
                isOrdered,
                versionResponsibility);
    }

    @Override
    public Ddi4CodeListGroup withVersionResponsibility(String versionResponsibility) {
        return new Ddi4CodeListGroup(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                typeOfCodeListGroup,
                codeListGroupName,
                label,
                codeListReference,
                codeListGroupReference,
                isOrdered,
                versionResponsibility);
    }
}
