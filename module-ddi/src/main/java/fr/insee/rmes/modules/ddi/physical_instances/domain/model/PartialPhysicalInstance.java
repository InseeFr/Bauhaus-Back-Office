package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import java.util.Date;

public record PartialPhysicalInstance(String id, String label, Date versionDate, String agency, String description) {

    public PartialPhysicalInstance(String id, String label, Date versionDate, String agency) {
        this(id, label, versionDate, agency, null);
    }
}
