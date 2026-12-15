package fr.insee.rmes.modules.codeslists.legacy.services;

public enum CodeListKind {
    FULL,
    PARTIAL;

    public boolean isPartial() {
        return this == PARTIAL;
    }
}
