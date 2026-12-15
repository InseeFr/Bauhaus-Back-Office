package fr.insee.rmes.modules.operations.legacy.model.documentations;

import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/**
 * Rapport SIMS, tel qu'écrit : c'est aussi le corps des requêtes de création et de modification.
 * Une erreur sur une rubrique est nommée par son indice ({@code rubrics[3].rangeType}), que le front
 * traduit en nom de rubrique.
 */
public class Documentation {

    private String id;

    private String idOperation;
    private String idSeries;
    private String idIndicator;

    private String created;

    private String updated;

    @NotBlank(message = REQUIRED)
    private String labelLg1;

    private String labelLg2;

    @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
    private List<@Valid DocumentationRubric> rubrics;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLabelLg1() {
        return labelLg1;
    }

    public void setLabelLg1(String labelLg1) {
        this.labelLg1 = labelLg1;
    }

    public String getLabelLg2() {
        return labelLg2;
    }

    public void setLabelLg2(String labelLg2) {
        this.labelLg2 = labelLg2;
    }

    public List<DocumentationRubric> getRubrics() {
        return rubrics;
    }

    public void setRubrics(List<DocumentationRubric> rubrics) {
        this.rubrics = rubrics;
    }

    public String getIdTarget() {
        if (StringUtils.isNotEmpty(idOperation)) {
            return idOperation;
        }
        if (StringUtils.isNotEmpty(idSeries)) {
            return idSeries;
        }
        if (StringUtils.isNotEmpty(idIndicator)) {
            return idIndicator;
        }
        return null;
    }

    public String getIdSeries() {
        return idSeries;
    }

    public void setIdSeries(String idSeries) {
        this.idSeries = idSeries;
    }

    public String getIdIndicator() {
        return idIndicator;
    }

    public void setIdIndicator(String idIndicator) {
        this.idIndicator = idIndicator;
    }

    public String getIdOperation() {
        return idOperation;
    }

    public void setIdOperation(String idOperation) {
        this.idOperation = idOperation;
    }

    public String getCreated() {
        return created;
    }

    public void setCreated(String created) {
        this.created = created;
    }

    public String getUpdated() {
        return updated;
    }

    public void setUpdated(String updated) {
        this.updated = updated;
    }
}
