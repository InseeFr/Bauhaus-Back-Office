package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import fr.insee.rmes.colectica.client.dto.ColecticaItemResponse;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class GroupsBySeriesIndex {

    private static final Logger logger = LoggerFactory.getLogger(GroupsBySeriesIndex.class);

    record IndexedGroup(ColecticaItemResponse item, Set<String> userIds) {}

    private final Supplier<List<IndexedGroup>> loader;
    private volatile List<IndexedGroup> groups;

    GroupsBySeriesIndex(Supplier<List<IndexedGroup>> loader) {
        this.loader = loader;
    }

    Optional<ColecticaItemResponse> groupMirroring(Collection<String> seriesIris) {
        List<IndexedGroup> current = groups;
        if (current == null) {
            current = load();
        }
        return current.stream()
                .filter(group -> group.userIds().stream().anyMatch(seriesIris::contains))
                .map(IndexedGroup::item)
                .findFirst();
    }

    void invalidate() {
        groups = null;
    }

    private synchronized List<IndexedGroup> load() {
        List<IndexedGroup> current = groups;
        if (current != null) {
            return current;
        }
        long startedAt = System.currentTimeMillis();
        List<IndexedGroup> loaded = loader.get();
        groups = loaded;
        logger.info(
                "Groups by series cache computed: {} group(s) in {} ms",
                loaded.size(),
                System.currentTimeMillis() - startedAt);
        return loaded;
    }
}
