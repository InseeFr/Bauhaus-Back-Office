package fr.insee.rmes.modules.concepts.concept.webservice.response;

import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptExportSizes;

public record ConceptExportSizesResponse(long ods, long odtLg1, long odtLg2, long odtWithConcepts) {

    public static ConceptExportSizesResponse fromDomain(ConceptExportSizes sizes) {
        return new ConceptExportSizesResponse(sizes.ods(), sizes.odtLg1(), sizes.odtLg2(), sizes.odtWithConcepts());
    }
}
