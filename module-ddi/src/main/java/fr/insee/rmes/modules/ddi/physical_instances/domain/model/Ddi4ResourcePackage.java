package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Ddi4ResourcePackage(
        @JsonProperty("$type") String type,
        @JsonProperty("VersionDate") CogsDate versionDate,
        @JsonProperty("URN") String urn,
        @JsonProperty("Agency") String agency,
        @JsonProperty("ID") String id,
        @JsonProperty("Version") String version,
        @JsonProperty("Citation") Citation citation,
        @JsonProperty("TypeOfResourcePackage") CodeValue typeOfResourcePackage,
        @JsonProperty("CategorySchemeReference") List<Reference> categorySchemeReference,
        @JsonProperty("CodeListSchemeReference") List<Reference> codeListSchemeReference,
        @JsonProperty("VersionResponsibility") String versionResponsibility)
        implements Ddi4VersionedItem {

    public static final String TYPE_NAME = "ResourcePackage";

    @Override
    public Ddi4ResourcePackage withVersionDate(CogsDate versionDate) {
        return new Ddi4ResourcePackage(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                citation,
                typeOfResourcePackage,
                categorySchemeReference,
                codeListSchemeReference,
                versionResponsibility);
    }

    @Override
    public Ddi4ResourcePackage withVersionResponsibility(String versionResponsibility) {
        return new Ddi4ResourcePackage(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                citation,
                typeOfResourcePackage,
                categorySchemeReference,
                codeListSchemeReference,
                versionResponsibility);
    }
}
