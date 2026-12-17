package fr.insee.rmes.modules.ddi.physical_instances;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.Ddi4SchemaService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.GroupService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.StudyUnitService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.DDIRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.Ddi4SchemaRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.Ddi4SchemaValidator;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.GroupRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.StudyUnitRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DDI3toDDI4ConverterServiceImpl;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DDI4toDDI3ConverterServiceImpl;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.Ddi4ToLifecycle33;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DomainDDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DomainDDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DomainDdi4SchemaService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DomainGroupService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DomainStudyUnitService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.Lifecycle33ToDdi4;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.converters.DDIItemConverter;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.converters.GroupDDIItemConverter;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.converters.StudyUnitDDIItemConverter;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaCacheNames;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaConfiguration;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.schema.ClasspathDdi4SchemaRepository;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.schema.NetworkntDdi4SchemaValidator;
import fr.insee.rmes.modules.operation.operations.domain.port.serverside.OperationIrisPort;
import fr.insee.rmes.modules.operation.series.domain.port.serverside.SeriesCreatorsPort;
import fr.insee.rmes.modules.operation.series.infrastructure.CachingSeriesCreatorsAdapter;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class PhysicalInstanceConfiguration {

    @Bean
    DDIService ddiService(
            DDIRepository repository,
            SeriesCreatorsPort seriesCreatorsPort,
            OperationIrisPort operationIrisPort,
            CacheManager cacheManager,
            Environment environment) {
        // Cache réservé aux listes : les contrôles d'écriture (GraphDbStampChecker) relisent GraphDB.
        SeriesCreatorsPort cachedCreators = new CachingSeriesCreatorsAdapter(
                seriesCreatorsPort, cacheManager.getCache(ColecticaCacheNames.SERIES_CREATORS));
        return new DomainDDIService(
                repository,
                cachedCreators,
                operationIrisPort,
                Clock.systemDefaultZone(),
                hiddenPhysicalInstanceFields(environment));
    }

    static Set<String> hiddenPhysicalInstanceFields(Environment environment) {
        return Binder.get(environment)
                .bind("fr.insee.rmes.bauhaus.hidden-fields.physical-instance", Bindable.setOf(String.class))
                .orElse(Set.of());
    }

    @Bean
    Ddi4SchemaRepository ddi4SchemaRepository() {
        return new ClasspathDdi4SchemaRepository();
    }

    @Bean
    Ddi4SchemaValidator ddi4SchemaValidator(Ddi4SchemaRepository ddi4SchemaRepository) {
        return new NetworkntDdi4SchemaValidator(ddi4SchemaRepository);
    }

    @Bean
    Ddi4SchemaService ddi4SchemaService(
            Ddi4SchemaRepository ddi4SchemaRepository, Ddi4SchemaValidator ddi4SchemaValidator) {
        return new DomainDdi4SchemaService(ddi4SchemaRepository, ddi4SchemaValidator);
    }

    @Bean
    DDI4toDDI3ConverterService ddi4toDdi3ConverterService(ColecticaConfiguration colecticaConfiguration) {
        return new DDI4toDDI3ConverterServiceImpl(
                colecticaConfiguration.server().itemTypes(),
                colecticaConfiguration.server().versionResponsibility());
    }

    @Bean
    DDI3toDDI4ConverterService ddi3toDdi4ConverterService(ColecticaConfiguration colecticaConfiguration) {
        return new DDI3toDDI4ConverterServiceImpl(
                colecticaConfiguration.server().itemTypes());
    }

    @Bean
    Ddi4ToLifecycle33 ddi4ToLifecycle33(ColecticaConfiguration colecticaConfiguration) {
        return new Ddi4ToLifecycle33(colecticaConfiguration.server().versionResponsibility());
    }

    @Bean
    Lifecycle33ToDdi4 lifecycle33ToDdi4() {
        return new Lifecycle33ToDdi4();
    }

    @Bean
    GroupService groupService(GroupRepository groupRepository) {
        return new DomainGroupService(groupRepository);
    }

    @Bean
    StudyUnitService studyUnitService(StudyUnitRepository studyUnitRepository) {
        return new DomainStudyUnitService(studyUnitRepository);
    }

    @Bean
    DDIItemConverter groupDDIItemConverter() {
        return new GroupDDIItemConverter();
    }

    @Bean
    DDIItemConverter studyUnitDDIItemConverter() {
        return new StudyUnitDDIItemConverter();
    }

    @Bean
    DDIItemConvertService ddiItemConvertService(
            List<DDIItemConverter> converters,
            DDI3toDDI4ConverterService ddi3toDdi4ConverterService,
            ColecticaConfiguration colecticaConfiguration,
            ObjectMapper objectMapper) {
        return new DomainDDIItemConvertService(
                converters,
                ddi3toDdi4ConverterService,
                colecticaConfiguration.server().itemTypes(),
                objectMapper);
    }
}
