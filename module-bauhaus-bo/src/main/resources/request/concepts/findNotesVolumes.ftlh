SELECT ?id (SUM(?length) AS ?notes) (SUM(?definitionLg1Length) AS ?definitionLg1) (SUM(?definitionLg2Length) AS ?definitionLg2)
WHERE {
    GRAPH ${CONCEPTS_GRAPH} {
        {
            SELECT ?id ?concept (MAX(?version) AS ?lastVersion)
            WHERE {
                VALUES ?id { <#list IDS as id>${id} </#list>}
                ?concept skos:notation ?id ;
                         rdf:type skos:Concept ;
                         ?versionedLink ?versionedNote .
                FILTER(?versionedLink IN (skos:definition, skos:scopeNote, skos:editorialNote, skos:changeNote))
                ?versionedNote insee:conceptVersion ?version .
            }
            GROUP BY ?id ?concept
        }
        ?concept ?noteLink ?note .
        FILTER(?noteLink IN (skos:definition, skos:scopeNote, skos:editorialNote, skos:changeNote))
        ?note insee:conceptVersion ?lastVersion ;
              rdf:value ?value ;
              dcterms:language ?language .
        BIND(STRLEN(?value) AS ?length)
        BIND(IF(?noteLink = skos:definition && STR(?language) = ${LG1}, ?length, 0) AS ?definitionLg1Length)
        BIND(IF(?noteLink = skos:definition && STR(?language) = ${LG2}, ?length, 0) AS ?definitionLg2Length)
    }
}
GROUP BY ?id
