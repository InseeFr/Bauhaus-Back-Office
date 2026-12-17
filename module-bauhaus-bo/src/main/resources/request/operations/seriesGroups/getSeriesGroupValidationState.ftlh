SELECT ?state
FROM ${OPERATIONS_GRAPH}
WHERE {
    ${GROUP} insee:validationState ?state .
}
