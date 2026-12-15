package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import java.util.List;
import org.junit.jupiter.api.Test;

class ColecticaSetReaderTest {

    @Test
    void with_top_level_reference_keeps_every_item_of_the_response() {
        Ddi4CodeListGroup group = new Ddi4CodeListGroup(
                Ddi4CodeListGroup.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:clg-1:1",
                "fr.insee",
                "clg-1",
                "1",
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        Ddi4Response response = new Ddi4Response(
                Ddi4Response.SCHEMA_ID,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(group),
                null,
                null);

        Ddi4Response withReference = ColecticaSetReader.withTopLevelReference(
                response, Reference.of("fr.insee", "clg-1", "1", Ddi4CodeListGroup.TYPE_NAME));

        assertThat(withReference.items()).containsExactly(group);
    }
}
