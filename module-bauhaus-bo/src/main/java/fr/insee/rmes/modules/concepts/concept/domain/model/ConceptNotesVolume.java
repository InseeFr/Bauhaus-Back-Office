package fr.insee.rmes.modules.concepts.concept.domain.model;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public record ConceptNotesVolume(ConceptId id, long notes, long definitionLg1, long definitionLg2) {

    public static List<ConceptNotesVolume> completed(List<String> ids, List<ConceptNotesVolume> measured) {
        Map<ConceptId, ConceptNotesVolume> byId =
                measured.stream().collect(Collectors.toMap(ConceptNotesVolume::id, Function.identity()));
        return ids.stream()
                .map(ConceptId::new)
                .map(id -> byId.getOrDefault(id, new ConceptNotesVolume(id, 0, 0, 0)))
                .toList();
    }
}
