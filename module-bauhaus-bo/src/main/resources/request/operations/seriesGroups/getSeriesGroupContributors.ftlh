SELECT ?contributor
FROM ${OPERATIONS_GRAPH}
WHERE {
    ${GROUP} dc:contributor ?contributor .
}
