package fr.insee.rmes.modules.operations.series_groups.webservice;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroupMember;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SeriesGroupResponse(
        String id,
        String prefLabelLg1,
        String prefLabelLg2,
        String descriptionLg1,
        String descriptionLg2,
        String creator,
        List<String> contributor,
        String validationState,
        String created,
        String modified,
        List<SeriesGroupMember> series) {

    static SeriesGroupResponse fromDomain(SeriesGroup group) {
        return new SeriesGroupResponse(
                group.id(),
                group.prefLabelLg1(),
                group.prefLabelLg2(),
                group.descriptionLg1(),
                group.descriptionLg2(),
                group.creator(),
                group.contributors(),
                group.validationState(),
                group.created(),
                group.modified(),
                group.series());
    }
}
