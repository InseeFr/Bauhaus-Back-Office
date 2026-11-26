package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import java.util.Date;
import java.util.List;

/**
 * Ligne aplatie de la recherche avancée d'instances physiques : une PhysicalInstance jointe à sa
 * StudyUnit parente et à son Group parent, avec les libellés déjà résolus. Le front filtre/visualise
 * ces lignes par {@code label} (PI), {@code studyUnitLabel} et {@code groupLabel}.
 *
 * <p>Les champs StudyUnit/Group peuvent être {@code null} pour une PI qui n'est rattachée à aucune
 * StudyUnit résolvable (PI orpheline). Les titres alternatifs ({@code r:Citation/r:AlternateTitle},
 * toutes langues confondues) de la StudyUnit et du Group permettent de les retrouver par leur sigle ;
 * liste vide quand il n'y en a pas.
 */
public record PhysicalInstanceSearchRow(
        String agency,
        String id,
        String label,
        Date versionDate,
        String studyUnitAgency,
        String studyUnitId,
        String studyUnitLabel,
        String groupAgency,
        String groupId,
        String groupLabel,
        List<String> studyUnitAlternateTitles,
        List<String> groupAlternateTitles,
        String description) {

    public PhysicalInstanceSearchRow(
            String agency,
            String id,
            String label,
            Date versionDate,
            String studyUnitAgency,
            String studyUnitId,
            String studyUnitLabel,
            String groupAgency,
            String groupId,
            String groupLabel,
            List<String> studyUnitAlternateTitles,
            List<String> groupAlternateTitles) {
        this(
                agency,
                id,
                label,
                versionDate,
                studyUnitAgency,
                studyUnitId,
                studyUnitLabel,
                groupAgency,
                groupId,
                groupLabel,
                studyUnitAlternateTitles,
                groupAlternateTitles,
                null);
    }
}
