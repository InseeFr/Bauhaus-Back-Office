package fr.insee.rmes.modules.codeslists.legacy.services.export;

import fr.insee.rmes.domain.exceptions.RmesException;

public interface CodesListExport {
    ExportedCodesList exportCodesList(String notation) throws RmesException;
}
