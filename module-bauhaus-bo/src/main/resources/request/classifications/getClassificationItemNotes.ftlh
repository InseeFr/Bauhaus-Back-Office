SELECT
?definitionLg1Uri ?definitionLg1
?definitionLg2Uri ?definitionLg2
?scopeNoteLg1Uri ?scopeNoteLg1
?scopeNoteLg2Uri ?scopeNoteLg2
?coreContentNoteLg1Uri ?coreContentNoteLg1
?coreContentNoteLg2Uri ?coreContentNoteLg2
?additionalContentNoteLg1Uri ?additionalContentNoteLg1
?additionalContentNoteLg2Uri ?additionalContentNoteLg2
?exclusionNoteLg1Uri ?exclusionNoteLg1
?exclusionNoteLg2Uri ?exclusionNoteLg2
?changeNoteLg1Uri ?changeNoteLg1
?changeNoteLg2Uri ?changeNoteLg2
?changeNoteDate
?definitionLg1ValidFrom ?definitionLg1ValidUntil ?definitionLg2ValidFrom ?definitionLg2ValidUntil
?scopeNoteLg1ValidFrom ?scopeNoteLg1ValidUntil ?scopeNoteLg2ValidFrom ?scopeNoteLg2ValidUntil
?coreContentNoteLg1ValidFrom ?coreContentNoteLg1ValidUntil ?coreContentNoteLg2ValidFrom ?coreContentNoteLg2ValidUntil
?additionalContentNoteLg1ValidFrom ?additionalContentNoteLg1ValidUntil ?additionalContentNoteLg2ValidFrom ?additionalContentNoteLg2ValidUntil
?exclusionNoteLg1ValidFrom ?exclusionNoteLg1ValidUntil ?exclusionNoteLg2ValidFrom ?exclusionNoteLg2ValidUntil
?changeNoteLg1ValidFrom ?changeNoteLg1ValidUntil ?changeNoteLg2ValidFrom ?changeNoteLg2ValidUntil

WHERE {
    ?item skos:inScheme ?classification .
    FILTER(REGEX(STR(?classification),${CLASSIFICATION_URI_PATTERN}))
    FILTER(STRENDS(STR(?item),${ITEM_URI_SUFFIX}))

    OPTIONAL {
        ?item skos:definition ?definitionLg1Uri .
        ?definitionLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?definitionLg1Uri rdf:value ?definitionLg1 .
        ?definitionLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?definitionLg1Uri insee:validFrom ?definitionLg1ValidFrom }
        OPTIONAL { ?definitionLg1Uri insee:validUntil ?definitionLg1ValidUntil }
    } .

    OPTIONAL {
        ?item skos:definition ?definitionLg2Uri .
        ?definitionLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?definitionLg2Uri rdf:value ?definitionLg2 .
        ?definitionLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?definitionLg2Uri insee:validFrom ?definitionLg2ValidFrom }
        OPTIONAL { ?definitionLg2Uri insee:validUntil ?definitionLg2ValidUntil }
    } .

    OPTIONAL {
        ?item skos:scopeNote ?scopeNoteLg1Uri .
        ?scopeNoteLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?scopeNoteLg1Uri rdf:value ?scopeNoteLg1 .
        ?scopeNoteLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?scopeNoteLg1Uri insee:validFrom ?scopeNoteLg1ValidFrom }
        OPTIONAL { ?scopeNoteLg1Uri insee:validUntil ?scopeNoteLg1ValidUntil }
    } .

    OPTIONAL {
        ?item skos:scopeNote ?scopeNoteLg2Uri .
        ?scopeNoteLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?scopeNoteLg2Uri rdf:value ?scopeNoteLg2 .
        ?scopeNoteLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?scopeNoteLg2Uri insee:validFrom ?scopeNoteLg2ValidFrom }
        OPTIONAL { ?scopeNoteLg2Uri insee:validUntil ?scopeNoteLg2ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:coreContentNote ?coreContentNoteLg1Uri .
        ?coreContentNoteLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?coreContentNoteLg1Uri rdf:value ?coreContentNoteLg1 .
        ?coreContentNoteLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?coreContentNoteLg1Uri insee:validFrom ?coreContentNoteLg1ValidFrom }
        OPTIONAL { ?coreContentNoteLg1Uri insee:validUntil ?coreContentNoteLg1ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:coreContentNote ?coreContentNoteLg2Uri .
        ?coreContentNoteLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?coreContentNoteLg2Uri rdf:value ?coreContentNoteLg2 .
        ?coreContentNoteLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?coreContentNoteLg2Uri insee:validFrom ?coreContentNoteLg2ValidFrom }
        OPTIONAL { ?coreContentNoteLg2Uri insee:validUntil ?coreContentNoteLg2ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:additionalContentNote ?additionalContentNoteLg1Uri .
        ?additionalContentNoteLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?additionalContentNoteLg1Uri rdf:value ?additionalContentNoteLg1 .
        ?additionalContentNoteLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?additionalContentNoteLg1Uri insee:validFrom ?additionalContentNoteLg1ValidFrom }
        OPTIONAL { ?additionalContentNoteLg1Uri insee:validUntil ?additionalContentNoteLg1ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:additionalContentNote ?additionalContentNoteLg2Uri .
        ?additionalContentNoteLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?additionalContentNoteLg2Uri rdf:value ?additionalContentNoteLg2 .
        ?additionalContentNoteLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?additionalContentNoteLg2Uri insee:validFrom ?additionalContentNoteLg2ValidFrom }
        OPTIONAL { ?additionalContentNoteLg2Uri insee:validUntil ?additionalContentNoteLg2ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:exclusionNote ?exclusionNoteLg1Uri .
        ?exclusionNoteLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?exclusionNoteLg1Uri rdf:value ?exclusionNoteLg1 .
        ?exclusionNoteLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?exclusionNoteLg1Uri insee:validFrom ?exclusionNoteLg1ValidFrom }
        OPTIONAL { ?exclusionNoteLg1Uri insee:validUntil ?exclusionNoteLg1ValidUntil }
    } .

    OPTIONAL {
        ?item xkos:exclusionNote ?exclusionNoteLg2Uri .
        ?exclusionNoteLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?exclusionNoteLg2Uri rdf:value ?exclusionNoteLg2 .
        ?exclusionNoteLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?exclusionNoteLg2Uri insee:validFrom ?exclusionNoteLg2ValidFrom }
        OPTIONAL { ?exclusionNoteLg2Uri insee:validUntil ?exclusionNoteLg2ValidUntil }
    } .

    OPTIONAL {
        ?item skos:changeNote ?changeNoteLg1Uri .
        ?changeNoteLg1Uri dcterms:issued ?changeNoteDate .
        ?changeNoteLg1Uri dcterms:language ${LG1}^^xsd:language .
        ?changeNoteLg1Uri rdf:value ?changeNoteLg1 .
        ?changeNoteLg1Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?changeNoteLg1Uri insee:validFrom ?changeNoteLg1ValidFrom }
        OPTIONAL { ?changeNoteLg1Uri insee:validUntil ?changeNoteLg1ValidUntil }
    } .

    OPTIONAL {
        ?item skos:changeNote ?changeNoteLg2Uri .
        ?changeNoteLg2Uri dcterms:language ${LG2}^^xsd:language .
        ?changeNoteLg2Uri rdf:value ?changeNoteLg2 .
        ?changeNoteLg2Uri insee:conceptVersion ${CONCEPT_VERSION}^^xsd:int .
        OPTIONAL { ?changeNoteLg2Uri insee:validFrom ?changeNoteLg2ValidFrom }
        OPTIONAL { ?changeNoteLg2Uri insee:validUntil ?changeNoteLg2ValidUntil }
    } .
}
