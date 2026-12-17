package fr.insee.rmes.modules.operations.legacy.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonFormat.Shape;
import fr.insee.rmes.modules.commons.legacy.model.links.OperationsLink;
import java.util.List;
import java.util.Objects;

public class Indicator {

    public String id;

    public String prefLabelLg1;

    public String prefLabelLg2;

    public String altLabelLg1;

    public String altLabelLg2;

    public String abstractLg1;

    public String abstractLg2;

    public String historyNoteLg1;

    public String historyNoteLg2;

    public String accrualPeriodicityCode;

    public String accrualPeriodicityList;

    @JsonFormat(shape = Shape.ARRAY)
    public List<String> publishers;

    @JsonFormat(shape = Shape.ARRAY)
    public List<String> contributors;

    @JsonFormat(shape = Shape.ARRAY)
    public List<String> creators;

    public List<OperationsLink> seeAlso;

    public List<OperationsLink> replaces;

    public List<OperationsLink> isReplacedBy;

    public List<OperationsLink> wasGeneratedBy;

    public String idSims;

    private String created;

    @JsonAlias({"updated", "modified"})
    private String updated;

    public String validationState;

    public Indicator() {}

    public static Indicator of(String id) {
        Indicator indicator = new Indicator();
        indicator.id = id;
        return indicator;
    }

    public String getId() {
        return id;
    }

    public String getPrefLabelLg1() {
        return prefLabelLg1;
    }

    public String getPrefLabelLg2() {
        return prefLabelLg2;
    }

    public String getAltLabelLg1() {
        return altLabelLg1;
    }

    public String getAltLabelLg2() {
        return altLabelLg2;
    }

    public String getAbstractLg1() {
        return abstractLg1;
    }

    public String getAbstractLg2() {
        return abstractLg2;
    }

    public String getHistoryNoteLg1() {
        return historyNoteLg1;
    }

    public String getHistoryNoteLg2() {
        return historyNoteLg2;
    }

    public String getAccrualPeriodicityCode() {
        return accrualPeriodicityCode;
    }

    public String getAccrualPeriodicityList() {
        return accrualPeriodicityList;
    }

    public List<String> getPublishers() {
        return publishers;
    }

    public List<String> getContributors() {
        return contributors;
    }

    public List<OperationsLink> getSeeAlso() {
        return seeAlso;
    }

    public List<OperationsLink> getReplaces() {
        return replaces;
    }

    public List<OperationsLink> getIsReplacedBy() {
        return isReplacedBy;
    }

    public List<OperationsLink> getWasGeneratedBy() {
        return wasGeneratedBy;
    }

    public boolean isWasGeneratedByEmpty() {
        return this.wasGeneratedBy == null || this.wasGeneratedBy.isEmpty();
    }

    public String getIdSims() {
        return idSims;
    }

    public List<String> getCreators() {
        return creators;
    }

    public String getValidationState() {
        return validationState;
    }

    public void setValidationState(String validationState) {
        this.validationState = validationState;
    }

    public void setPublishers(List<String> publishers) {
        this.publishers = publishers;
    }

    public void setCreators(List<String> creators) {
        this.creators = creators;
    }

    public void setPrefLabelLg1(String prefLabelLg1) {
        this.prefLabelLg1 = prefLabelLg1;
    }

    public void setPrefLabelLg2(String prefLabelLg2) {
        this.prefLabelLg2 = prefLabelLg2;
    }

    public void setAltLabelLg1(String altLabelLg1) {
        this.altLabelLg1 = altLabelLg1;
    }

    public void setAltLabelLg2(String altLabelLg2) {
        this.altLabelLg2 = altLabelLg2;
    }

    public void setAbstractLg1(String abstractLg1) {
        this.abstractLg1 = abstractLg1;
    }

    public void setAbstractLg2(String abstractLg2) {
        this.abstractLg2 = abstractLg2;
    }

    public void setHistoryNoteLg1(String historyNoteLg1) {
        this.historyNoteLg1 = historyNoteLg1;
    }

    public void setHistoryNoteLg2(String historyNoteLg2) {
        this.historyNoteLg2 = historyNoteLg2;
    }

    public void setAccrualPeriodicityCode(String accrualPeriodicityCode) {
        this.accrualPeriodicityCode = accrualPeriodicityCode;
    }

    public void setAccrualPeriodicityList(String accrualPeriodicityList) {
        this.accrualPeriodicityList = accrualPeriodicityList;
    }

    public void setContributors(List<String> contributors) {
        this.contributors = contributors;
    }

    public void setSeeAlso(List<OperationsLink> seeAlso) {
        this.seeAlso = seeAlso;
    }

    public void setReplaces(List<OperationsLink> replaces) {
        this.replaces = replaces;
    }

    public void setIsReplacedBy(List<OperationsLink> isReplacedBy) {
        this.isReplacedBy = isReplacedBy;
    }

    public void setWasGeneratedBy(List<OperationsLink> wasGeneratedBy) {
        this.wasGeneratedBy = wasGeneratedBy;
    }

    public void setIdSims(String idSims) {
        this.idSims = idSims;
    }

    public void setId(String id) {
        this.id = id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                abstractLg1,
                abstractLg2,
                accrualPeriodicityCode,
                accrualPeriodicityList,
                altLabelLg1,
                altLabelLg2,
                contributors,
                creators,
                historyNoteLg1,
                historyNoteLg2,
                id,
                idSims,
                isReplacedBy,
                prefLabelLg1,
                prefLabelLg2,
                publishers,
                replaces,
                seeAlso,
                wasGeneratedBy,
                validationState);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        Indicator other = (Indicator) obj;
        return Objects.equals(abstractLg1, other.abstractLg1)
                && Objects.equals(abstractLg2, other.abstractLg2)
                && Objects.equals(accrualPeriodicityCode, other.accrualPeriodicityCode)
                && Objects.equals(accrualPeriodicityList, other.accrualPeriodicityList)
                && Objects.equals(altLabelLg1, other.altLabelLg1)
                && Objects.equals(altLabelLg2, other.altLabelLg2)
                && Objects.equals(contributors, other.contributors)
                && Objects.equals(creators, other.creators)
                && Objects.equals(historyNoteLg1, other.historyNoteLg1)
                && Objects.equals(historyNoteLg2, other.historyNoteLg2)
                && Objects.equals(id, other.id)
                && Objects.equals(idSims, other.idSims)
                && Objects.equals(isReplacedBy, other.isReplacedBy)
                && Objects.equals(prefLabelLg1, other.prefLabelLg1)
                && Objects.equals(prefLabelLg2, other.prefLabelLg2)
                && Objects.equals(publishers, other.publishers)
                && Objects.equals(replaces, other.replaces)
                && Objects.equals(seeAlso, other.seeAlso)
                && Objects.equals(wasGeneratedBy, other.wasGeneratedBy)
                && Objects.equals(validationState, other.validationState);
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
