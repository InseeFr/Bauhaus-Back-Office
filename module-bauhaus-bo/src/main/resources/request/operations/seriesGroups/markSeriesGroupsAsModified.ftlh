DELETE {
    GRAPH ${OPERATIONS_GRAPH} {
        ?group insee:validationState ?state .
    }
}
INSERT {
    GRAPH ${OPERATIONS_GRAPH} {
        ?group insee:validationState "Modified" .
    }
}
WHERE {
    GRAPH ${OPERATIONS_GRAPH} {
        VALUES ?group { <#list GROUPS as GROUP>${GROUP} </#list>}
        ?group insee:validationState ?state .
        FILTER (?state = "Validated")
    }
}
