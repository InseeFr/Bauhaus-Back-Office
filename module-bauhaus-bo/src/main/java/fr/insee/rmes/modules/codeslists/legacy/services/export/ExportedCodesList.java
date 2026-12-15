package fr.insee.rmes.modules.codeslists.legacy.services.export;

import java.util.List;

public record ExportedCodesList(String notation, String labelLg1, String labelLg2, List<ExportedCode> codes) {}
