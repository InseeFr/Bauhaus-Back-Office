DELETE {
    GRAPH ${OPERATIONS_GRAPH} {
        ?group rdfs:member ${SERIES} .
    }
}
WHERE {
    GRAPH ${OPERATIONS_GRAPH} {
        ?group a rdf:Bag ;
            rdfs:member ${SERIES} .
    }
}
<#if GROUPS?has_content>
;
INSERT {
    GRAPH ${OPERATIONS_GRAPH} {
        ?group rdfs:member ${SERIES} .
    }
}
WHERE {
    GRAPH ${OPERATIONS_GRAPH} {
        VALUES ?group { <#list GROUPS as GROUP>${GROUP} </#list>}
        ?group a rdf:Bag .
    }
}
</#if>
