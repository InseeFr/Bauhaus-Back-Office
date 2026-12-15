package fr.insee.rmes.modules.concepts.legacy.services.notes;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.concepts.concept.domain.model.notes.DatableNote;
import fr.insee.rmes.modules.concepts.concept.domain.model.notes.VersionableNote;
import fr.insee.rmes.modules.concepts.concept.domain.model.notes.concepts.ConceptsDatedNoteTypes;
import fr.insee.rmes.modules.concepts.concept.domain.model.notes.concepts.ConceptsVersionnedNoteTypes;
import fr.insee.rmes.modules.concepts.legacy.model.Concept;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.springframework.stereotype.Component;

@Component
public class NoteManager {

    final NotesRepository notesRepository;
    private final BauhausIriFactory iriFactory;

    public NoteManager(NotesRepository notesRepository, BauhausIriFactory iriFactory) {
        this.notesRepository = notesRepository;
        this.iriFactory = iriFactory;
    }

    public List<List<IRI>> setNotes(Concept concept, Model model) throws RmesException {
        List<VersionableNote> versionableNotes = concept.getVersionableNotes();
        List<DatableNote> datableNotes = concept.getDatableNotes();

        String conceptId = concept.getId();
        String conceptVersion = notesRepository.getConceptVersion(concept);

        List<IRI> notesToDelete = new ArrayList<>();
        List<IRI> notesToUpdate = new ArrayList<>();

        Set<String> versionableNoteTypesInConcept = new HashSet<>();

        if (versionableNotes != null) {
            setVersionableNotes(
                    concept,
                    model,
                    versionableNotes,
                    conceptId,
                    conceptVersion,
                    notesToDelete,
                    versionableNoteTypesInConcept);
        }

        Set<String> versionableNoteTypes = new HashSet<>();
        for (ConceptsVersionnedNoteTypes c : ConceptsVersionnedNoteTypes.values()) {
            versionableNoteTypes.add(c.toString());
        }
        versionableNoteTypes.removeAll(versionableNoteTypesInConcept);
        setVersionableNoteTypes(concept, model, conceptId, conceptVersion, versionableNoteTypes);

        if (datableNotes != null) {
            setDatableNotes(concept, model, datableNotes, conceptId, notesToDelete);
        }

        // Keep historical notes
        notesRepository.keepHistoricalNotes(conceptId, conceptVersion, model);

        List<List<IRI>> notesToDeleteAndUpdate = new ArrayList<>();
        notesToDeleteAndUpdate.add(notesToDelete);
        notesToDeleteAndUpdate.add(notesToUpdate);

        return notesToDeleteAndUpdate;
    }

    private void setVersionableNotes(
            Concept concept,
            Model model,
            List<VersionableNote> versionableNotes,
            String conceptId,
            String conceptVersion,
            List<IRI> notesToDelete,
            Set<String> versionableNoteTypesInConcept)
            throws RmesException {
        for (VersionableNote versionableNote : versionableNotes) {
            versionableNoteTypesInConcept.add(versionableNote.getNoteType());
            for (ConceptsVersionnedNoteTypes c : ConceptsVersionnedNoteTypes.values()) {
                if (c.toString().equals(versionableNote.getNoteType())) {
                    versionableNote.setPath(c.pathComponent());
                    versionableNote.setPredicat(c.owlProperty());
                    versionableNote.setLang(c.lang());
                    versionableNote.setConceptVersion(conceptVersion);
                    versionableNote.setVersion(notesRepository.getVersion(concept, versionableNote, "1"));
                    if (Boolean.TRUE.equals(concept.getVersioning())) {
                        // Close previous note
                        notesRepository.closeRdfVersionableNote(conceptId, versionableNote, model);
                    } else if (Boolean.FALSE.equals(concept.getCreation())) {
                        // Delete note in the current conceptVersion
                        notesToDelete.add(iriFactory.versionableNote(conceptId, versionableNote));
                    }
                    break;
                }
            }
            if (!versionableNote.getContent().isEmpty()
                    && !versionableNote.getContent().equals("<div xmlns=\"http://www.w3.org/1999/xhtml\"></div>")) {
                notesRepository.createRdfVersionableNote(conceptId, versionableNote, model);
            }
        }
    }

    private void setDatableNotes(
            Concept concept, Model model, List<DatableNote> datableNotes, String conceptId, List<IRI> notesToDelete)
            throws RmesException {
        for (DatableNote datableNote : datableNotes) {
            for (ConceptsDatedNoteTypes c : ConceptsDatedNoteTypes.values()) {
                if (c.toString().equals(datableNote.getNoteType())) {
                    datableNote.setPath(c.pathComponent());
                    datableNote.setPredicat(c.owlProperty());
                    datableNote.setLang(c.lang());
                    datableNote.setConceptVersion(notesRepository.getConceptVersion(concept));
                }
            }
            notesRepository.deleteDatableNote(conceptId, datableNote, notesToDelete);
            notesRepository.createRdfDatableNote(conceptId, datableNote, model);
        }
    }

    private void setVersionableNoteTypes(
            Concept concept, Model model, String conceptId, String conceptVersion, Set<String> versionableNoteTypes)
            throws RmesException {
        for (String noteType : versionableNoteTypes) {
            ConceptsVersionnedNoteTypes versionnedNoteType = ConceptsVersionnedNoteTypes.getByName(noteType);
            VersionableNote versionableNote = new VersionableNote();
            versionableNote.setPath(versionnedNoteType.pathComponent());
            versionableNote.setConceptVersion(conceptVersion);
            versionableNote.setLang(versionnedNoteType.lang());
            versionableNote.setPredicat(versionnedNoteType.owlProperty());
            versionableNote.setVersion(notesRepository.getLastVersion(concept, versionableNote, "0"));
            // Update concept version of unchanged versionable notes
            if (Boolean.TRUE.equals(concept.getVersioning())) {
                String previousConceptVersion = String.valueOf(Integer.parseInt(conceptVersion) - 1);
                versionableNote.setConceptVersion(previousConceptVersion);
                notesRepository.updateNoteConceptVersion(conceptId, versionableNote, model);
            }
            // Keep link with unchanged notes of this concept version
            else if (Boolean.FALSE.equals(concept.getCreation())) {
                notesRepository.keepNote(conceptId, versionableNote, model);
            }
        }
    }
}
