package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DuplicateDdiValueException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ValueType;
import java.util.List;
import org.junit.jupiter.api.Test;

class UniquenessValidatorTest {

    @Test
    void should_reject_two_variables_with_the_same_name() {
        Ddi4Response payload =
                withVariables(variable("v1", "AGE", "Âge"), variable("v2", " AGE ", "Âge de la personne"));

        DuplicateDdiValueException exception =
                assertThrows(DuplicateDdiValueException.class, () -> UniquenessValidator.validate(payload));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_VARIABLE_NAME, exception.code());
        assertEquals("AGE", exception.params().get("value"));
    }

    @Test
    void should_reject_two_variables_with_the_same_label_in_the_same_language() {
        Ddi4Response payload = withVariables(variable("v1", "AGE", "Âge"), variable("v2", "AGE2", "Âge"));

        DuplicateDdiValueException exception =
                assertThrows(DuplicateDdiValueException.class, () -> UniquenessValidator.validate(payload));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_VARIABLE_LABEL, exception.code());
        assertEquals("Âge", exception.params().get("value"));
    }

    @Test
    void should_accept_the_same_label_in_two_different_languages() {
        Ddi4Response payload = withVariables(
                variable("v1", "AGE", LangStrings.of("fr-FR", "Age")),
                variable("v2", "AGE2", LangStrings.of("en-IE", "Age")));

        assertDoesNotThrow(() -> UniquenessValidator.validate(payload));
    }

    @Test
    void should_accept_variables_without_label() {
        Ddi4Response payload = withVariables(variable("v1", "AGE", List.of()), variable("v2", "AGE2", List.of()));

        assertDoesNotThrow(() -> UniquenessValidator.validate(payload));
    }

    @Test
    void should_reject_two_codes_with_the_same_value_in_a_list() {
        Ddi4CodeList codeList = codeList("cl-1", code("c1", "1", "cat-1"), code("c2", "1", "cat-2"));
        Ddi4Response payload =
                withCodeLists(List.of(codeList), List.of(category("cat-1", "Oui"), category("cat-2", "Non")));

        DuplicateDdiValueException exception =
                assertThrows(DuplicateDdiValueException.class, () -> UniquenessValidator.validate(payload));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_CODE_VALUE, exception.code());
        assertEquals("1", exception.params().get("value"));
        assertEquals("cl-1", exception.params().get("id"));
    }

    @Test
    void should_reject_a_duplicate_code_value_nested_in_a_hierarchical_list() {
        Code child = code("c2", "1", "cat-2");
        Code parent = new Code(
                Code.TYPE_NAME,
                null,
                "fr.insee",
                "c1",
                "1",
                Reference.of("fr.insee", "cat-1", "1", "Category"),
                ValueType.of("1"),
                List.of(child));
        Ddi4Response payload = withCodeLists(
                List.of(codeList("cl-1", parent)), List.of(category("cat-1", "Oui"), category("cat-2", "Non")));

        DuplicateDdiValueException exception =
                assertThrows(DuplicateDdiValueException.class, () -> UniquenessValidator.validate(payload));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_CODE_VALUE, exception.code());
    }

    @Test
    void should_accept_the_same_code_value_in_two_different_lists() {
        Ddi4Response payload = withCodeLists(
                List.of(codeList("cl-1", code("c1", "1", "cat-1")), codeList("cl-2", code("c2", "1", "cat-2"))),
                List.of(category("cat-1", "Oui"), category("cat-2", "Non")));

        assertDoesNotThrow(() -> UniquenessValidator.validate(payload));
    }

    @Test
    void should_reject_two_categories_with_the_same_label_in_a_list() {
        Ddi4CodeList codeList = codeList("cl-1", code("c1", "1", "cat-1"), code("c2", "2", "cat-2"));
        Ddi4Response payload =
                withCodeLists(List.of(codeList), List.of(category("cat-1", "Oui"), category("cat-2", "Oui")));

        DuplicateDdiValueException exception =
                assertThrows(DuplicateDdiValueException.class, () -> UniquenessValidator.validate(payload));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_CATEGORY_LABEL, exception.code());
        assertEquals("Oui", exception.params().get("value"));
        assertEquals("cl-1", exception.params().get("id"));
    }

    @Test
    void should_accept_the_same_category_label_in_two_different_lists() {
        Ddi4Response payload = withCodeLists(
                List.of(codeList("cl-1", code("c1", "1", "cat-1")), codeList("cl-2", code("c2", "1", "cat-2"))),
                List.of(category("cat-1", "Oui"), category("cat-2", "Oui")));

        assertDoesNotThrow(() -> UniquenessValidator.validate(payload));
    }

    private static Ddi4Variable variable(String id, String name, String label) {
        return variable(id, name, LangStrings.of("fr-FR", label));
    }

    private static Ddi4Variable variable(String id, String name, List<LangString> label) {
        return new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                null,
                LangStrings.of("fr-FR", name),
                label,
                null,
                null,
                null);
    }

    private static Code code(String id, String value, String categoryId) {
        return new Code(
                Code.TYPE_NAME,
                null,
                "fr.insee",
                id,
                "1",
                Reference.of("fr.insee", categoryId, "1", "Category"),
                ValueType.of(value),
                null);
    }

    private static Ddi4CodeList codeList(String id, Code... codes) {
        return new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                null,
                LangStrings.of("fr-FR", "Liste " + id),
                null,
                List.of(codes));
    }

    private static Ddi4Category category(String id, String label) {
        return new Ddi4Category(
                Ddi4Category.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                null,
                LangStrings.of("fr-FR", label));
    }

    private static Ddi4Response withVariables(Ddi4Variable... variables) {
        return new Ddi4Response(Ddi4Response.SCHEMA_ID, null, null, null, List.of(variables), null, null, null);
    }

    private static Ddi4Response withCodeLists(List<Ddi4CodeList> codeLists, List<Ddi4Category> categories) {
        return new Ddi4Response(Ddi4Response.SCHEMA_ID, null, null, null, null, codeLists, categories, null);
    }
}
