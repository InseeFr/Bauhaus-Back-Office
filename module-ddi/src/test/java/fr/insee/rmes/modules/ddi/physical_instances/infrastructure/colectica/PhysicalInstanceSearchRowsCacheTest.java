package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.interceptor.SimpleKey;

class PhysicalInstanceSearchRowsCacheTest {

    private final Cache cache = new ConcurrentMapCache(ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS);

    private final PhysicalInstanceSearchRowsCache searchRowsCache = new PhysicalInstanceSearchRowsCache(cache, "fr-FR");

    @Test
    void refresh_leavesAnEmptyRegionEmpty() {
        searchRowsCache.refresh("fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", "New PI")));

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_leavesARegionHoldingNullUntouched() {
        cache.put(SimpleKey.EMPTY, null);

        searchRowsCache.refresh("fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", "New PI")));

        assertThat(cache.get(SimpleKey.EMPTY)).isNotNull();
        assertThat(cache.get(SimpleKey.EMPTY).get()).isNull();
    }

    @Test
    void refresh_copiesLabelAndVersionDateOntoTheRowsOfThePhysicalInstanceOnly() {
        cache.put(
                SimpleKey.EMPTY,
                List.of(
                        row("fr.insee", "pi-1", "Old PI"),
                        row("fr.insee", "pi-2", "Other"),
                        row("other", "pi-1", "Other")));

        searchRowsCache.refresh("fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", "New PI")));

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::label).containsExactly("New PI", "Other", "Other");
        assertThat(rows().getFirst().versionDate()).isEqualTo(Date.from(Instant.parse("2026-10-02T10:00:00Z")));
        assertThat(rows().getFirst().studyUnitLabel()).isEqualTo("Recensement 2024");
        assertThat(rows().get(1).versionDate()).isNull();
    }

    @Test
    void refresh_prefersTheNonBlankTitleInTheDefaultLanguage() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee",
                "pi-1",
                savedWithTitles(
                        new LangString("en-GB", "English PI"),
                        new LangString("fr-FR", null),
                        new LangString("fr-FR", " "),
                        new LangString("fr-FR", "PI française")));

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::label).containsExactly("PI française");
    }

    @Test
    void refresh_fallsBackOnTheFirstNonBlankTitleWithoutTitleInTheDefaultLanguage() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee",
                "pi-1",
                savedWithTitles(new LangString("en-GB", ""), new LangString("en-GB", "English PI")));

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::label).containsExactly("English PI");
    }

    @Test
    void refresh_leavesTheVersionDateEmptyWhenTheSavedPhysicalInstanceHasNone() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee", "pi-1", saved(null, new Citation(List.of(new LangString("fr-FR", "New PI")))));

        assertThat(rows().getFirst().label()).isEqualTo("New PI");
        assertThat(rows().getFirst().versionDate()).isNull();
    }

    @Test
    void refresh_clearsTheRegionWhenThePhysicalInstanceIsNotCached() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-2", "Other")));

        searchRowsCache.refresh("fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", "New PI")));

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_clearsTheRegionWithoutSavedPhysicalInstance() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh("fr.insee", "pi-1", null);

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_clearsTheRegionWhenTheSavedPhysicalInstanceHasNoCitation() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh("fr.insee", "pi-1", saved(CogsDate.ofDateTime("2026-10-02T10:00:00"), null));

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_clearsTheRegionWhenTheSavedPhysicalInstanceHasNoTitle() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee", "pi-1", saved(CogsDate.ofDateTime("2026-10-02T10:00:00"), new Citation(null)));

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_clearsTheRegionWhenEveryTitleIsBlank() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", " "), new LangString("en-GB", null)));

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void refresh_copiesTheDescriptionInTheDefaultLanguage() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Old PI")));

        searchRowsCache.refresh(
                "fr.insee",
                "pi-1",
                saved(
                        CogsDate.ofDateTime("2026-10-02T10:00:00"),
                        new Citation(
                                List.of(new LangString("fr-FR", "New PI")),
                                null,
                                List.of(
                                        new LangString("en-GB", "September file"),
                                        new LangString("fr-FR", "Fichier de septembre")))));

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::description).containsExactly("Fichier de septembre");
    }

    @Test
    void refresh_removesTheDescriptionOfARowWhenTheSavedPhysicalInstanceHasNone() {
        cache.put(SimpleKey.EMPTY, List.of(withDescription(row("fr.insee", "pi-1", "Old PI"), "Ancienne")));

        searchRowsCache.refresh("fr.insee", "pi-1", savedWithTitles(new LangString("fr-FR", "New PI")));

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::description).containsOnlyNulls();
    }

    @Test
    void add_carriesTheDescriptionOfTheCreatedPhysicalInstance() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Sœur")));
        Ddi4PhysicalInstance created = created("pi-new", "Nouvelle PI");
        Ddi4PhysicalInstance described = new Ddi4PhysicalInstance(
                created.type(),
                created.versionDate(),
                created.urn(),
                created.agency(),
                created.id(),
                created.version(),
                null,
                new Citation(created.citation().title(), null, List.of(new LangString("fr-FR", "Décrite"))),
                List.of());

        searchRowsCache.add(described, "fr.insee", "su-1");

        assertThat(rows().getLast().description()).isEqualTo("Décrite");
    }

    private static PhysicalInstanceSearchRow withDescription(PhysicalInstanceSearchRow row, String description) {
        return new PhysicalInstanceSearchRow(
                row.agency(),
                row.id(),
                row.label(),
                row.versionDate(),
                row.studyUnitAgency(),
                row.studyUnitId(),
                row.studyUnitLabel(),
                row.groupAgency(),
                row.groupId(),
                row.groupLabel(),
                row.studyUnitAlternateTitles(),
                row.groupAlternateTitles(),
                description);
    }

    @Test
    void add_leavesAnEmptyRegionEmpty() {
        searchRowsCache.add(created("pi-new", "Nouvelle PI"), "fr.insee", "su-1");

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void add_appendsARowCarryingTheParentsOfACachedSiblingOfTheSameStudyUnit() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Sœur")));

        searchRowsCache.add(created("pi-new", "Nouvelle PI"), "fr.insee", "su-1");

        assertThat(rows())
                .extracting(
                        PhysicalInstanceSearchRow::id,
                        PhysicalInstanceSearchRow::label,
                        PhysicalInstanceSearchRow::studyUnitId,
                        PhysicalInstanceSearchRow::studyUnitLabel,
                        PhysicalInstanceSearchRow::groupId,
                        PhysicalInstanceSearchRow::groupLabel)
                .containsExactly(
                        tuple("pi-1", "Sœur", "su-1", "Recensement 2024", "g1", "Groupe BPE"),
                        tuple("pi-new", "Nouvelle PI", "su-1", "Recensement 2024", "g1", "Groupe BPE"));
        assertThat(rows().getLast().versionDate()).isEqualTo(Date.from(Instant.parse("2026-10-02T10:00:00Z")));
    }

    @Test
    void add_appendsAnOrphanRowWithoutStudyUnit() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Autre")));

        searchRowsCache.add(created("pi-new", "Orpheline"), null, null);

        PhysicalInstanceSearchRow added = rows().getLast();
        assertThat(added.id()).isEqualTo("pi-new");
        assertThat(added.label()).isEqualTo("Orpheline");
        assertThat(added.studyUnitId()).isNull();
        assertThat(added.groupLabel()).isNull();
    }

    @Test
    void add_replacesTheRowOfAPhysicalInstanceRewrittenWithTheSameIdentifier() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-new", "Ancienne")));

        searchRowsCache.add(created("pi-new", "Réécrite"), "fr.insee", "su-1");

        assertThat(rows()).extracting(PhysicalInstanceSearchRow::label).containsExactly("Réécrite");
    }

    @Test
    void add_clearsTheRegionWhenNoCachedRowKnowsTheStudyUnit() {
        // Première PI de l'étude : ses libellés et son groupe ne sont pas connus du cache.
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Autre")));

        searchRowsCache.add(created("pi-new", "Nouvelle PI"), "fr.insee", "su-unknown");

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void add_clearsTheRegionWhenTheCreatedPhysicalInstanceHasNoTitle() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Sœur")));

        searchRowsCache.add(saved(CogsDate.ofDateTime("2026-10-02T10:00:00"), null), "fr.insee", "su-1");

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void add_clearsTheRegionWithoutCreatedPhysicalInstance() {
        cache.put(SimpleKey.EMPTY, List.of(row("fr.insee", "pi-1", "Sœur")));

        searchRowsCache.add(null, "fr.insee", "su-1");

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    private static Ddi4PhysicalInstance created(String id, String label) {
        return new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime("2026-10-02T10:00:00"),
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                null,
                new Citation(List.of(new LangString("fr-FR", label))),
                List.of());
    }

    @SuppressWarnings("unchecked")
    private List<PhysicalInstanceSearchRow> rows() {
        return cache.get(SimpleKey.EMPTY, List.class);
    }

    private static Ddi4PhysicalInstance savedWithTitles(LangString... titles) {
        return saved(CogsDate.ofDateTime("2026-10-02T10:00:00"), new Citation(Arrays.asList(titles)));
    }

    private static Ddi4PhysicalInstance saved(CogsDate versionDate, Citation citation) {
        return new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                versionDate,
                "urn:ddi:fr.insee:pi-1:2",
                "fr.insee",
                "pi-1",
                "2",
                null,
                citation,
                List.of());
    }

    private static PhysicalInstanceSearchRow row(String agency, String id, String label) {
        return new PhysicalInstanceSearchRow(
                agency,
                id,
                label,
                null,
                "fr.insee",
                "su-1",
                "Recensement 2024",
                "fr.insee",
                "g1",
                "Groupe BPE",
                List.of(),
                List.of());
    }
}
