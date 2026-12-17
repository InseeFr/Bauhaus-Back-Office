package fr.insee.rmes.utils;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.operations.legacy.services.documentations.documents.DocumentsRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import javax.xml.transform.TransformerException;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class ExportResponseBuilder {
    private static final Logger logger = LoggerFactory.getLogger(ExportResponseBuilder.class);
    private static final String CAN_T_GENERATE_CODEBOOK = "Can't generate codebook";
    private static final String NULL_STREAM = "Stream is null";

    final int maxLength;

    final DocumentsRepository documentsRepository;

    public ExportResponseBuilder(
            @Value("${fr.insee.rmes.bauhaus.filenames.maxlength}") int maxLength,
            DocumentsRepository documentsRepository) {
        this.maxLength = maxLength;
        this.documentsRepository = documentsRepository;
    }

    public ResponseEntity<Resource> exportAsODT(
            String fileName,
            Map<String, String> xmlContent,
            String xslFile,
            String xmlPattern,
            String zip,
            String objectType)
            throws RmesException {
        return exportAsFileByExtension(
                fileName, xmlContent, xslFile, xmlPattern, zip, objectType, FilesUtils.ODT_EXTENSION);
    }

    public ResponseEntity<Resource> exportAsODS(
            String fileName,
            Map<String, String> xmlContent,
            String xslFile,
            String xmlPattern,
            String zip,
            String objectType)
            throws RmesException {
        return exportAsFileByExtension(
                fileName, xmlContent, xslFile, xmlPattern, zip, objectType, FilesUtils.ODS_EXTENSION);
    }

    private ResponseEntity<Resource> exportAsFileByExtension(
            String fileName,
            Map<String, String> xmlContent,
            String xslFile,
            String xmlPattern,
            String zip,
            String objectType,
            String extension)
            throws RmesException {
        logger.debug("Begin To export {} as Response", objectType);
        fileName = FilesUtils.generateFinalFileNameWithoutExtension(fileName.replace(extension, ""), maxLength);

        ByteArrayResource resource;
        try (InputStream input =
                exportAsInputStream(fileName, xmlContent, xslFile, xmlPattern, zip, objectType, extension)) {
            if (input == null)
                throw new RmesException(HttpStatus.INTERNAL_SERVER_ERROR, CAN_T_GENERATE_CODEBOOK, NULL_STREAM);
            resource = new ByteArrayResource(IOUtils.toByteArray(input));
        } catch (IOException e) {
            logger.error("Failed to getBytes of resource");
            throw new RmesException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), "IOException");
        }
        logger.debug("End To export {} as Response", objectType);

        HttpHeaders responseHeaders = HttpUtils.generateHttpHeaders(fileName, extension);

        return ResponseEntity.ok()
                .headers(responseHeaders)
                .contentLength(resource.contentLength())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    public InputStream exportAsInputStream(
            String fileName,
            Map<String, String> xmlContent,
            String xslFile,
            String xmlPattern,
            String zip,
            String objectType,
            String extension)
            throws RmesException {
        logger.debug("Begin To export {} as InputStream", objectType);

        fileName = fileName.replace(extension, ""); // Remove extension if exists

        File output;
        try {
            output = PrivateTempFiles.file(Constants.OUTPUT, FilesUtils.getExtension(Constants.XML))
                    .toFile();
        } catch (IOException e) {
            throw new RmesException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    e.getMessage(),
                    e.getClass().getSimpleName());
        }
        output.deleteOnExit();

        URL xslUrl = getClass().getResource(xslFile);
        String xslSystemId = (xslUrl != null) ? xslUrl.toString() : null;

        try (InputStream xslFileIS = getClass().getResourceAsStream(xslFile);
                InputStream odtFileIS = getClass().getResourceAsStream(xmlPattern);
                InputStream zipToCompleteIS = getClass().getResourceAsStream(zip);
                OutputStream osOutputFile = FileUtils.openOutputStream(output);
                PrintStream printStream = new PrintStream(osOutputFile)) {

            Path tempDir = PrivateTempFiles.directory("forExport");
            Path finalPath = Paths.get(tempDir.toString(), fileName + extension);

            // transform
            XsltUtils.xsltTransform(xmlContent, odtFileIS, xslFileIS, xslSystemId, printStream, tempDir);
            // create odt
            XsltUtils.createOdtFromXml(output, finalPath, zipToCompleteIS, tempDir);

            logger.debug("End To export {} as InputStream", objectType);

            return Files.newInputStream(finalPath);
        } catch (IOException | TransformerException e) {
            throw new RmesException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    e.getMessage(),
                    e.getClass().getSimpleName());
        }
    }

    public ResponseEntity<Object> exportFilesAsResponse(Map<String, String> xmlContent) throws RmesException {
        logger.debug("Begin To export temp files as Response");
        Path tempDir;

        try {
            tempDir = PrivateTempFiles.directory("xmlFiles");

            // Add all files in a tempDirectory
            for (Map.Entry<String, String> entry : xmlContent.entrySet()) {
                String paramName = entry.getKey();
                String xmlData = entry.getValue();
                Path tempFile = Files.createTempFile(tempDir, paramName, FilesUtils.XML_EXTENSION);
                Files.write(tempFile, xmlData.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
            }

            // zip tempDirectory
            FilesUtils.zipDirectory(tempDir.toFile());

            logger.debug("End To export temp files as Response");

            HttpHeaders responseHeaders = HttpUtils.generateHttpHeaders("xmlFiles", FilesUtils.ZIP_EXTENSION);
            Resource resource =
                    new UrlResource(Paths.get(tempDir.toString(), tempDir.getFileName() + FilesUtils.ZIP_EXTENSION)
                            .toUri());
            return ResponseEntity.ok().headers(responseHeaders).body(resource);

        } catch (IOException e1) {
            throw new RmesException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    e1.getMessage(),
                    e1.getClass().getSimpleName());
        }
    }

    public static String toValidationStatus(String validationState, boolean fem) {
        return switch (ValidationStatus.fromValue(validationState)) {
            case VALIDATED -> fem ? "Publiée" : "Publié";
            case MODIFIED -> fem ? "Provisoire déjà publiée" : "Provisoire déjà publié";
            case UNPUBLISHED -> "Provisoire";
        };
    }
}
