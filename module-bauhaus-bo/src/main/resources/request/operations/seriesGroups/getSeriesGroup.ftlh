SELECT ?id ?prefLabelLg1 ?prefLabelLg2 ?descriptionLg1 ?descriptionLg2 ?creator ?validationState ?created ?modified
FROM ${OPERATIONS_GRAPH}
WHERE {
    ${GROUP} a rdf:Bag ;
        dcterms:identifier ?id ;
        dcterms:title ?prefLabelLg1 .
    FILTER (lang(?prefLabelLg1) = ${LG1})
    OPTIONAL { ${GROUP} dcterms:title ?prefLabelLg2 . FILTER (lang(?prefLabelLg2) = ${LG2}) }
    OPTIONAL { ${GROUP} dcterms:description ?descriptionLg1 . FILTER (lang(?descriptionLg1) = ${LG1}) }
    OPTIONAL { ${GROUP} dcterms:description ?descriptionLg2 . FILTER (lang(?descriptionLg2) = ${LG2}) }
    OPTIONAL { ${GROUP} dc:creator ?creator }
    OPTIONAL { ${GROUP} insee:validationState ?validationState }
    OPTIONAL { ${GROUP} dcterms:created ?created }
    OPTIONAL { ${GROUP} dcterms:modified ?modified }
}
LIMIT 1
