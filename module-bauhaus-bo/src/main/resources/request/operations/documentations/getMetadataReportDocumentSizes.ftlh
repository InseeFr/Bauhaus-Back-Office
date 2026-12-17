SELECT DISTINCT ?url ?size
WHERE {
    GRAPH ${DOCUMENTATION_GRAPH_IRI} {
        ?rubric insee:additionalMaterial ?material .
        OPTIONAL { ?material rdf:rest*/rdf:first ?listed . }
    }
    BIND(COALESCE(?listed, ?material) AS ?document)
    GRAPH ${DOCUMENTS_GRAPH} {
        ?document rdf:type foaf:Document ;
                  <http://schema.org/url> ?url .
        OPTIONAL { ?document dcterms:extent ?size . }
    }
    FILTER(STRSTARTS(STR(?url), "file:"))
}
