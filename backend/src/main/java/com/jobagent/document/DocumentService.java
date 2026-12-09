package com.jobagent.document;

import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.Hashing;
import com.jobagent.config.AppProperties;
import com.jobagent.matching.Languages;
import com.jobagent.matching.SkillVocabulary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DocumentService {
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?:\\+|00)?\\d[\\d .-]{7,16}\\d");
    private static final Set<String> CV_TYPES = Set.of(FileTypeDetector.PDF, FileTypeDetector.DOCX);
    private static final Set<String> OTHER_TYPES = Set.of(FileTypeDetector.PDF, FileTypeDetector.DOCX,
            FileTypeDetector.PNG, FileTypeDetector.JPEG);

    private final DocumentRepository repo;
    private final DocumentStorage storage;
    private final AuditService audit;
    private final long maxBytes;

    public DocumentService(DocumentRepository repo, DocumentStorage storage, AuditService audit, AppProperties props) {
        this.repo = repo;
        this.storage = storage;
        this.audit = audit;
        this.maxBytes = props.storage().maxFileBytes();
    }

    @Transactional(readOnly = true)
    public List<Document> list(UUID userId) {
        return repo.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public Document get(UUID userId, UUID id) {
        return repo.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Document"));
    }

    @Transactional
    public Document upload(UUID userId, DocumentType type, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ApiException(ErrorCode.BAD_REQUEST, "Fichier vide");
        if (file.getSize() > maxBytes) throw new ApiException(ErrorCode.FILE_TOO_LARGE, "Fichier trop volumineux (10 Mo maximum)");
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Lecture du fichier impossible");
        }
        String mime = FileTypeDetector.detect(content)
                .filter(m -> (type == DocumentType.CV ? CV_TYPES : OTHER_TYPES).contains(m))
                .orElseThrow(() -> new ApiException(ErrorCode.UNSUPPORTED_FILE, type == DocumentType.CV
                        ? "Le CV doit etre un PDF ou un DOCX" : "Formats acceptes : PDF, DOCX, PNG, JPEG"));
        // Hook antivirus : brancher ici une analyse (ex. ClamAV) avant tout traitement si disponible.
        int version = repo.maxVersion(userId, type) + 1;
        String key = userId + "/" + UUID.randomUUID() + FileTypeDetector.extension(mime);
        storage.write(key, content);
        Document d = new Document(userId, type, safeName(file.getOriginalFilename(), mime), mime, content.length,
                version, key, Hashing.sha256(content));
        repo.save(d);
        audit.record(userId, "DOCUMENT_UPLOADED", "DOCUMENT", d.getId(), Map.of("type", type.name(), "version", version));
        return d;
    }

    @Transactional(readOnly = true)
    public byte[] content(Document d) {
        return storage.read(d.getStorageKey());
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        Document d = get(userId, id);
        repo.delete(d);
        repo.flush();
        storage.delete(d.getStorageKey());
        audit.record(userId, "DOCUMENT_DELETED", "DOCUMENT", id, null);
    }

    @Transactional(readOnly = true)
    public CvExtraction extract(UUID userId, UUID id) {
        Document d = get(userId, id);
        String text;
        try {
            text = TextExtractor.extract(content(d), d.getMimeType());
        } catch (IOException | RuntimeException e) {
            throw new ApiException(ErrorCode.UNSUPPORTED_FILE, "Texte du document illisible (PDF scanne ou protege ?)");
        }
        List<String> skills = new ArrayList<>(SkillVocabulary.find(text));
        List<CvExtraction.Lang> langs = Languages.mentions(text).stream()
                .map(m -> new CvExtraction.Lang(m.code(), Languages.name(m.code()), m.level())).toList();
        CvParser.Parsed parsed = CvParser.parse(text);
        return new CvExtraction(parsed.fullName(), parsed.headline(), parsed.linkedin(), skills, langs,
                distinct(EMAIL.matcher(text)), distinct(PHONE.matcher(text)), parsed.education(), parsed.experiences(),
                text.strip().replaceAll("\\s+", " ").substring(0, Math.min(1500, text.strip().replaceAll("\\s+", " ").length())));
    }

    private static List<String> distinct(Matcher m) {
        Set<String> s = new LinkedHashSet<>();
        while (m.find() && s.size() < 5) s.add(m.group().trim());
        return new ArrayList<>(s);
    }

    private static String safeName(String original, String mime) {
        String base = original == null ? "document" : original.replaceAll("[\\\\/]", "_").replaceAll("[^\\p{L}\\p{N}._ -]", "");
        if (base.isBlank()) base = "document";
        if (base.length() > 200) base = base.substring(0, 200);
        String ext = FileTypeDetector.extension(mime);
        return base.toLowerCase(Locale.ROOT).endsWith(ext) ? base : base + ext;
    }
}
