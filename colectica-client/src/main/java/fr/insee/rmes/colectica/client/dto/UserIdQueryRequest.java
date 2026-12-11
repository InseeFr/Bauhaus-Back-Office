package fr.insee.rmes.colectica.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record UserIdQueryRequest(
        @JsonProperty("itemTypes") List<String> itemTypes,
        @JsonProperty("searchLatestVersion") boolean searchLatestVersion,
        @JsonProperty("searchTerms") List<String> searchTerms,
        @JsonProperty("searchTargets") List<String> searchTargets) {

    public static final String USER_ID_TARGET = "UserId";

    public UserIdQueryRequest(List<String> itemTypes, List<String> userIds) {
        this(itemTypes, true, userIds, List.of(USER_ID_TARGET));
    }
}
