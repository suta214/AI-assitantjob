package com.jobagent.document;

import com.jobagent.config.CurrentUser;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
    private final DocumentService service;

    public DocumentController(DocumentService service) { this.service = service; }

    @GetMapping
    public List<DocumentDto> list() {
        return service.list(CurrentUser.id()).stream().map(DocumentDto::of).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDto upload(@RequestParam("file") MultipartFile file, @RequestParam("type") DocumentType type) {
        return DocumentDto.of(service.upload(CurrentUser.id(), type, file));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean inline) {
        Document d = service.get(CurrentUser.id(), id);
        ContentDisposition cd = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(d.getFilename(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'self'; sandbox")
                .contentType(MediaType.parseMediaType(d.getMimeType()))
                .body(service.content(d));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(CurrentUser.id(), id);
    }

    public record LanguageRequest(@jakarta.validation.constraints.Size(max = 5) String language) {}

    /** Langue du document (ex. CV en anglais), utilisee pour choisir le CV dans la langue de l'offre. */
    @PatchMapping("/{id}")
    public DocumentDto setLanguage(@PathVariable UUID id, @jakarta.validation.Valid @RequestBody LanguageRequest req) {
        return DocumentDto.of(service.setLanguage(CurrentUser.id(), id, req.language()));
    }

    @PostMapping("/{id}/extract")
    public CvExtraction extract(@PathVariable UUID id) {
        return service.extract(CurrentUser.id(), id);
    }
}
