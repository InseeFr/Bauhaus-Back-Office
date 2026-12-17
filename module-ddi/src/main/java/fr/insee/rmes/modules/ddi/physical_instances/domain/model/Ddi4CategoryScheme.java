package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * DDI4 CategoryScheme domain model.
 * <p>
 * A CategoryScheme is the container under which a group's categories are filed. It references the
 * categories it contains through {@code categoryReference} (DDI 3.3 {@code <CategoryReference>}
 * elements). Like {@link Ddi4CodeListScheme} it is filed under the group's {@link Ddi4LogicalProduct},
 * and carries a {@code Label} rather than a {@code Citation}, so it deliberately does not implement
 * {@link Ddi4Item}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Ddi4CategoryScheme(
        @JsonProperty("$type") String type,
        @JsonProperty("VersionDate") CogsDate versionDate,
        @JsonProperty("URN") String urn,
        @JsonProperty("Agency") String agency,
        @JsonProperty("ID") String id,
        @JsonProperty("Version") String version,
        @JsonProperty("Label") List<LangString> label,
        @JsonProperty("CategoryReference") List<Reference> categoryReference,
        @JsonProperty("CategoryGroupReference") List<Reference> categoryGroupReference,
        @JsonProperty("VersionResponsibility") String versionResponsibility)
        implements Ddi4VersionedItem {

    public static final String TYPE_NAME = "CategoryScheme";

    public Ddi4CategoryScheme(
            String type,
            CogsDate versionDate,
            String urn,
            String agency,
            String id,
            String version,
            List<LangString> label,
            List<Reference> categoryReference) {
        this(type, versionDate, urn, agency, id, version, label, categoryReference, null, null);
    }

    @Override
    public Ddi4CategoryScheme withVersionDate(CogsDate versionDate) {
        return new Ddi4CategoryScheme(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                label,
                categoryReference,
                categoryGroupReference,
                versionResponsibility);
    }

    @Override
    public Ddi4CategoryScheme withVersionResponsibility(String versionResponsibility) {
        return new Ddi4CategoryScheme(
                type,
                versionDate,
                urn,
                agency,
                id,
                version,
                label,
                categoryReference,
                categoryGroupReference,
                versionResponsibility);
    }
}
