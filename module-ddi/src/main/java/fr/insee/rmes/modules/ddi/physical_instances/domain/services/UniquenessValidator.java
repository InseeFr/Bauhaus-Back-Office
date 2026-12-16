package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DuplicateDdiValueException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

final class UniquenessValidator {

    private UniquenessValidator() {}

    static void validate(Ddi4Response payload) {
        List<Ddi4Variable> variables = orEmpty(payload.variable());
        firstDuplicate(variables, variable -> values(variable.variableName())).ifPresent(duplicate -> {
            throw DuplicateDdiValueException.variableName(duplicate.value());
        });
        firstDuplicate(variables, variable -> values(variable.label())).ifPresent(duplicate -> {
            throw DuplicateDdiValueException.variableLabel(duplicate.value());
        });

        Map<String, Ddi4Category> categoriesById = new HashMap<>();
        for (Ddi4Category category : orEmpty(payload.category())) {
            categoriesById.put(category.id(), category);
        }
        for (Ddi4CodeList codeList : orEmpty(payload.codeList())) {
            List<Code> codes = flatten(codeList.code());
            firstDuplicate(
                            codes,
                            code -> code.value() == null
                                    ? List.of()
                                    : values(List.of(
                                            new LangString(null, code.value().stringValue()))))
                    .ifPresent(duplicate -> {
                        throw DuplicateDdiValueException.codeValue(codeList.agency(), codeList.id(), duplicate.value());
                    });
            firstDuplicate(codes, code -> {
                        Ddi4Category category = code.categoryReference() == null
                                ? null
                                : categoriesById.get(code.categoryReference().id());
                        return category == null ? List.of() : values(category.label());
                    })
                    .ifPresent(duplicate -> {
                        throw DuplicateDdiValueException.categoryLabel(
                                codeList.agency(), codeList.id(), duplicate.value());
                    });
        }
    }

    private record LocalizedValue(String language, String value) {}

    private static <T> Optional<LocalizedValue> firstDuplicate(
            List<T> items, Function<T, List<LocalizedValue>> extractor) {
        Set<LocalizedValue> seen = new HashSet<>();
        for (T item : items) {
            for (LocalizedValue value : new HashSet<>(extractor.apply(item))) {
                if (!seen.add(value)) {
                    return Optional.of(value);
                }
            }
        }
        return Optional.empty();
    }

    private static List<LocalizedValue> values(List<LangString> strings) {
        List<LocalizedValue> values = new ArrayList<>();
        for (LangString string : orEmpty(strings)) {
            if (string.value() != null && !string.value().isBlank()) {
                values.add(new LocalizedValue(string.language(), string.value().strip()));
            }
        }
        return values;
    }

    private static List<Code> flatten(List<Code> codes) {
        List<Code> flat = new ArrayList<>();
        for (Code code : orEmpty(codes)) {
            flat.add(code);
            flat.addAll(flatten(code.code()));
        }
        return flat;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
