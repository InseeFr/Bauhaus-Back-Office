package fr.insee.rmes.modules.codeslists.legacy.services;

import static fr.insee.rmes.modules.codeslists.legacy.services.CodeListItem.getClassOperationsLink;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CodeListItemTest {

    @Test
    void shouldVerifyElementsWhenCreateCodeListItemClass() {

        CodeListItem codeListItem = CodeListItem.of("mockedCode", "mockedLabelLg1", "mockedLabelLg2", "mockedIri");
        CodeListItem codeListItemWithoutParameters = new CodeListItem();

        boolean isNullLastCodeUriSegment = codeListItem.getLastCodeUriSegment() == null
                && codeListItemWithoutParameters.getLastCodeUriSegment() == null;
        boolean isNullLastCodeUri =
                codeListItem.getCodeUri() == null && codeListItemWithoutParameters.getCodeUri() == null;
        boolean isNotNullClassLink =
                "fr.insee.rmes.modules.codeslists.legacy.services.CodeListItem".equals(getClassOperationsLink());

        assertTrue(isNullLastCodeUriSegment && isNullLastCodeUri && isNotNullClassLink);
    }
}
