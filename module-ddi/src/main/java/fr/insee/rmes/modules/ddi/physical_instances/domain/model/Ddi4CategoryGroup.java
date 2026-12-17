package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Ddi4CategoryGroup(
        @JsonProperty("$type") String type,
        @JsonProperty("VersionDate") CogsDate versionDate,
        @JsonProperty("URN") String urn,
        @JsonProperty("Agency") String agency,
        @JsonProperty("ID") String id,
        @JsonProperty("Version") String version,
        @JsonProperty("TypeOfCategoryGroup") CodeValue typeOfCategoryGroup,
        @JsonProperty("CategoryGroupName") List<LangString> categoryGroupName,
        @JsonProperty("Label") List<LangString> label,
        @JsonProperty("CategoryReference") List<Reference> categoryReference,
        @JsonProperty("CategoryGroupReference") List<Reference> categoryGroupReference,
        @JsonProperty("IsOrdered") Boolean isOrdered,
        @JsonProperty("VersionResponsibility") String versionResponsibility)
        implements Ddi4VersionedItem {

    public static final String TYPE_NAME = "CategoryGroup";

    @Override
    public Ddi4CategoryGroup withVersionDate(CogsDate versionDate) {
        return new Ddi4CategoryGroup(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                typeOfCategoryGroup,
                categoryGroupName,
                label,
                categoryReference,
                categoryGroupReference,
                isOrdered,
                versionResponsibility);
    }

    @Override
    public Ddi4CategoryGroup withVersionResponsibility(String versionResponsibility) {
        return new Ddi4CategoryGroup(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                typeOfCategoryGroup,
                categoryGroupName,
                label,
                categoryReference,
                categoryGroupReference,
                isOrdered,
                versionResponsibility);
    }
}
