ASK
FROM ${CONCEPTS_GRAPH}
WHERE {
    ?concept a skos:Concept ;
        skos:prefLabel ${LABEL} ;
        skos:notation ?notation .
    FILTER(STR(?notation) != ${ID})
}
