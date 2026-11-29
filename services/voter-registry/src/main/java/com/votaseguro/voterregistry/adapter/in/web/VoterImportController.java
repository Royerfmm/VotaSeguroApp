package com.votaseguro.voterregistry.adapter.in.web;

import com.votaseguro.voterregistry.adapter.in.web.dto.VoterImportResponse;
import com.votaseguro.voterregistry.adapter.in.web.imports.VoterFileReader;
import com.votaseguro.voterregistry.adapter.in.web.imports.VoterFileTemplate;
import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase;
import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportCommand;
import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportRow;
import com.votaseguro.voterregistry.config.ImportProperties;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bulk import of voters from a file (administrators only). The file goes in the multipart part "file".
 */
@RestController
@RequestMapping("/v1/voters/imports")
public class VoterImportController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ImportVotersUseCase importVoters;
    private final VoterFileReader reader;
    private final VoterFileTemplate template;
    private final ImportProperties properties;

    public VoterImportController(ImportVotersUseCase importVoters, VoterFileReader reader,
                                 VoterFileTemplate template, ImportProperties properties) {
        this.importVoters = importVoters;
        this.reader = reader;
        this.template = template;
        this.properties = properties;
    }

    /**
     * Validates the file and, unless {@code dryRun} is true, registers the valid rows. Answers 201 with the
     * report for a real import and 200 for a dry run.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VoterImportResponse> importFile(@RequestPart("file") MultipartFile file,
                                                          @RequestParam(defaultValue = "false") boolean dryRun,
                                                          @RequestAttribute(TransactionIdFilter.ATTRIBUTE)
                                                          String transactionId,
                                                          @AuthenticationPrincipal Jwt jwt) {
        String fileName = file.getOriginalFilename() == null ? "voters" : file.getOriginalFilename();
        List<ImportRow> rows = reader.read(fileName, bytes(file), properties.maxRows());
        VoterImport result = importVoters.importVoters(new ImportCommand(fileName, rows, dryRun), transactionId,
                jwt.getClaimAsString("username"));
        VoterImportResponse body = VoterImportResponse.from(result);
        return result.dryRun()
                ? ResponseEntity.ok(body)
                : ResponseEntity.created(URI.create("/v1/voters/imports/" + result.id())).body(body);
    }

    /** Report of a stored import, with the current progress of its login accounts. */
    @GetMapping("/{importId}")
    public VoterImportResponse get(@PathVariable UUID importId) {
        return VoterImportResponse.from(importVoters.getImport(importId));
    }

    /** Downloads the template: {@code format=xlsx} (default) or {@code format=csv}. */
    @GetMapping("/template")
    public ResponseEntity<byte[]> template(@RequestParam(defaultValue = "xlsx") String format) {
        boolean csv = "csv".equalsIgnoreCase(format);
        String fileName = csv ? "plantilla_votantes.csv" : "plantilla_votantes.xlsx";
        return ResponseEntity.ok()
                .contentType(csv ? new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8) : XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build()
                        .toString())
                .body(csv ? template.csv() : template.xlsx());
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID", "The file could not be read");
        }
    }
}
