SELECT DISTINCT ?resource
WHERE {
    VALUES ?resource { ${IRIS} }
    GRAPH ?graph { ?resource a ?type }
}
