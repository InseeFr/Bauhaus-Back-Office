SELECT ?language (SUM(STRLEN(?text)) AS ?length)
WHERE {
    GRAPH ${DOCUMENTATION_GRAPH_IRI} {
        ?rubric rdf:type dcmitype:Text ;
                dcterms:language ?languageIri ;
                rdf:value ?text .
    }
    BIND(REPLACE(STR(?languageIri), '^.*/', '') AS ?language)
}
GROUP BY ?language
