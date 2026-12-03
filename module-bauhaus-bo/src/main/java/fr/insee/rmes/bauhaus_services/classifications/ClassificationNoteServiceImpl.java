package fr.insee.rmes.bauhaus_services.classifications;

import fr.insee.rmes.bauhaus_services.rdf_utils.RdfTriples;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.ontologies.EVOC;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.XKOS;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.XhtmlToMarkdownUtils;
import org.apache.commons.lang3.StringUtils;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.springframework.stereotype.Service;

@Service
public class ClassificationNoteServiceImpl implements ClassificationNoteService {
    private final RepositoryGestion repositoryGestion;

    public ClassificationNoteServiceImpl(RepositoryGestion repositoryGestion) {
        this.repositoryGestion = repositoryGestion;
    }

    public void addNotes(Resource graph, String iri, String value, Model model) throws RmesException {
        if (StringUtils.isNotEmpty(iri)) {
            IRI noteIri = RdfTriples.iriAsIs(iri);
            repositoryGestion.deleteTripletByPredicate(noteIri, EVOC.NOTE_LITERAL, graph, null);
            repositoryGestion.deleteTripletByPredicate(noteIri, XKOS.PLAIN_TEXT, graph, null);
            repositoryGestion.deleteTripletByPredicate(noteIri, RDF.VALUE, graph, null);
            if (StringUtils.isNotEmpty(value)) {
                String html = XhtmlToMarkdownUtils.markdownToXhtml(value);
                String raw = html.replaceAll("<[^>]*>", "");
                model.add(
                        noteIri,
                        EVOC.NOTE_LITERAL,
                        RdfTriples.string("<div xmlns=\"http://www.w3.org/1999/xhtml\">" + html.trim() + "</div>"),
                        graph);
                model.add(noteIri, XKOS.PLAIN_TEXT, RdfTriples.string(raw), graph);
                model.add(noteIri, RDF.VALUE, RdfTriples.string(value), graph);
            }
        }
    }

    public void addValidity(Resource graph, String iri, String validFrom, String validUntil, Model model)
            throws RmesException {
        if (StringUtils.isNotEmpty(iri)) {
            IRI noteIri = RdfTriples.iriAsIs(iri);
            repositoryGestion.deleteTripletByPredicate(noteIri, INSEE.VALIDFROM, graph, null);
            repositoryGestion.deleteTripletByPredicate(noteIri, INSEE.VALIDUNTIL, graph, null);
            RdfTriples.addDateTime(noteIri, INSEE.VALIDFROM, validFrom, model, graph);
            RdfTriples.addDateTime(noteIri, INSEE.VALIDUNTIL, validUntil, model, graph);
        }
    }
}
