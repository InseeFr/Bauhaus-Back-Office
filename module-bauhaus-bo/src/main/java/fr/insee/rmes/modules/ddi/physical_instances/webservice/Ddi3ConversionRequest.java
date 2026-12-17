package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi3Response;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record Ddi3ConversionRequest(Ddi3Response.Ddi3Options options, List<@NotNull @Valid Item> items) {

    public record Item(
            @NotBlank(message = "itemType is required") String itemType,
            String agencyId,
            String version,
            String identifier,
            @NotBlank(message = "item is required") String item,
            String versionDate,
            String versionResponsibility,
            boolean isPublished,
            boolean isDeprecated,
            boolean isProvisional,
            String itemFormat) {

        Ddi3Response.Ddi3Item toDomain() {
            return new Ddi3Response.Ddi3Item(
                    itemType,
                    agencyId,
                    version,
                    identifier,
                    item,
                    versionDate,
                    versionResponsibility,
                    isPublished,
                    isDeprecated,
                    isProvisional,
                    itemFormat);
        }
    }

    Ddi3Response toDomain() {
        return new Ddi3Response(
                options,
                items == null ? null : items.stream().map(Item::toDomain).toList());
    }
}
