package fr.insee.rmes.modules.classifications.nomenclatures.webservice;

import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.REQUIRED;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Corps de la requête de modification d'un poste de nomenclature.
 * <p>
 * Le service réécrit le poste à partir de ce corps : tout champ que ce record ne déclare pas serait
 * effacé en base. Il reprend donc chaque champ qu'écrit
 * {@code ClassificationItemRepository.updateClassificationItem}. Le reste de ce que renvoie le front
 * est ignoré : l'identifiant (il vient du chemin), le poste parent par son identifiant (seul
 * {@code broaderURI} est écrit), les postes enfants et le statut de publication, que le service
 * recalcule à partir de l'état en base.
 *
 * @param altLabels les libellés courts du poste, un par longueur : chacun est réécrit sous son IRI.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClassificationItemRequest(
        @NotBlank(message = REQUIRED) String prefLabelLg1,
        @NotBlank(message = REQUIRED) String prefLabelLg2,
        String altLabelLg1,
        String altLabelLg2,
        String broaderURI,
        List<@Valid ShortLabelRequest> altLabels,
        String definitionLg1Uri,
        String definitionLg1,
        String definitionLg2Uri,
        String definitionLg2,
        String scopeNoteLg1Uri,
        String scopeNoteLg1,
        String scopeNoteLg2Uri,
        String scopeNoteLg2,
        String coreContentNoteLg1Uri,
        String coreContentNoteLg1,
        String coreContentNoteLg2Uri,
        String coreContentNoteLg2,
        String additionalContentNoteLg1Uri,
        String additionalContentNoteLg1,
        String additionalContentNoteLg2Uri,
        String additionalContentNoteLg2,
        String exclusionNoteLg1Uri,
        String exclusionNoteLg1,
        String exclusionNoteLg2Uri,
        String exclusionNoteLg2,
        String changeNoteLg1Uri,
        String changeNoteLg1,
        String changeNoteLg2Uri,
        String changeNoteLg2,
        String definitionLg1ValidFrom,
        String definitionLg1ValidUntil,
        String definitionLg2ValidFrom,
        String definitionLg2ValidUntil,
        String scopeNoteLg1ValidFrom,
        String scopeNoteLg1ValidUntil,
        String scopeNoteLg2ValidFrom,
        String scopeNoteLg2ValidUntil,
        String coreContentNoteLg1ValidFrom,
        String coreContentNoteLg1ValidUntil,
        String coreContentNoteLg2ValidFrom,
        String coreContentNoteLg2ValidUntil,
        String additionalContentNoteLg1ValidFrom,
        String additionalContentNoteLg1ValidUntil,
        String additionalContentNoteLg2ValidFrom,
        String additionalContentNoteLg2ValidUntil,
        String exclusionNoteLg1ValidFrom,
        String exclusionNoteLg1ValidUntil,
        String exclusionNoteLg2ValidFrom,
        String exclusionNoteLg2ValidUntil,
        String changeNoteLg1ValidFrom,
        String changeNoteLg1ValidUntil,
        String changeNoteLg2ValidFrom,
        String changeNoteLg2ValidUntil) {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Le corps attendu par le service legacy, qui le désérialise lui-même. */
    ClassificationItem toDomain(String id) {
        ClassificationItem item = MAPPER.convertValue(this, ClassificationItem.class);
        item.setId(id);
        return item;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ShortLabelRequest(
            String length,
            String shortLabelLg1,
            String shortLabelLg2,
            @NotBlank(message = REQUIRED) String shortLabelUri) {}
}
