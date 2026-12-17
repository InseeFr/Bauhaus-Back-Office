SELECT ?id ?labelLg1 ?labelLg2
FROM ${OPERATIONS_GRAPH}
WHERE {
    ${GROUP} rdfs:member ?series .
    ?series skos:prefLabel ?labelLg1 .
    FILTER (lang(?labelLg1) = ${LG1})
    OPTIONAL { ?series skos:prefLabel ?labelLg2 . FILTER (lang(?labelLg2) = ${LG2}) }
    BIND(STRAFTER(STR(?series), ${SERIES_BASE_URI}) AS ?id)
}
ORDER BY ?labelLg1
