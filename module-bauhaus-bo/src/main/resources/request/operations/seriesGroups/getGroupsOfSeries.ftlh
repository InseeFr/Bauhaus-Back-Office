SELECT ?id ?label
FROM ${OPERATIONS_GRAPH}
WHERE {
    ?group rdfs:member ${SERIES} ;
        a rdf:Bag ;
        dcterms:identifier ?id ;
        dcterms:title ?label .
    FILTER (lang(?label) = ${LG1})
}
ORDER BY ?label
