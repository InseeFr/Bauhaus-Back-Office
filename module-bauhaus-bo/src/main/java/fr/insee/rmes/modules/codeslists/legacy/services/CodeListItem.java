package fr.insee.rmes.modules.codeslists.legacy.services;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class CodeListItem {

    private static final String CLASS_LINK = "fr.insee.rmes.modules.codeslists.legacy.services.CodeListItem";

    private String iri;

    private String code;

    private String labelLg1;

    private String labelLg2;

    private String descriptionLg1;
    private String descriptionLg2;
    private String lastCodeUriSegment;
    private String codeUri;
    public List<String> broader;
    public List<String> narrower;
    public List<String> closeMatch;

    public CodeListItem() {
        super();
    }

    public static CodeListItem of(String code) {
        CodeListItem item = new CodeListItem();
        item.code = code;
        return item;
    }

    public static CodeListItem of(String code, String labelLg1, String labelLg2, String iri) {
        CodeListItem item = new CodeListItem();
        item.code = code;
        item.labelLg1 = labelLg1;
        item.labelLg2 = labelLg2;
        item.iri = iri;
        return item;
    }

    public String getCode() {
        return this.code;
    }

    public List<String> getBroader() {
        return this.broader;
    }

    public List<String> getNarrower() {
        return this.narrower;
    }

    public List<String> getCloseMatch() {
        return this.closeMatch;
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

    public void setCode(String code) {
        this.code = code;
    }

    public String getIri() {
        return iri;
    }

    public void setIri(String iri) {
        this.iri = iri;
    }

    public String getDescriptionLg1() {
        return descriptionLg1;
    }

    public String getDescriptionLg2() {
        return descriptionLg2;
    }

    public String getLastCodeUriSegment() {
        return lastCodeUriSegment;
    }

    public String getCodeUri() {
        return codeUri;
    }

    public static String getClassOperationsLink() {
        return CLASS_LINK;
    }
}
