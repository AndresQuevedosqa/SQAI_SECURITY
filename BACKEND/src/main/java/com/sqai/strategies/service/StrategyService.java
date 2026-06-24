package com.sqai.strategies.service;

import com.kraken.exceptions.IllegalOperationException;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.dto.StrategyJobResponse;
import com.sqai.strategies.dto.StrategyResponse;
import com.sqai.strategies.dto.StrategyVersionResponse;
import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyAudit;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.repository.StrategyRepository;
import com.sqai.strategies.repository.StrategyAuditRepository;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class StrategyService {
    @Autowired
    private N8nClient n8nClient;
    @Autowired
    private StrategyRepository strategyRepository;
    @Autowired
    private StrategyAuditRepository auditRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private MessageSource messageSource;
    @Autowired
    private SecurityUtils securityUtils;
    @Autowired
    private StrategyGenerationJobRepository strategyGenerationJobRepository;
    @Autowired(required = false)
    private SensitiveDataDetectorService sensitiveDataDetectorService;
    @Autowired(required = false)
    private StrategyAuditService strategyAuditService;
    @Autowired(required = false)
    private StrategyIngestionService strategyIngestionService;
    @Autowired(required = false)
    private StrategyNotificationService strategyNotificationService;
    @Autowired
    @Qualifier("strategyTaskExecutor")
    private Executor strategyTaskExecutor;
    @Autowired(required = false)
    private StrategyVersionService strategyVersionService;

    // Configurable properties (could be injected)
    private static final int MIN_INPUT_CHARS = 150;
    private static final int MAX_INPUT_CHARS = 12000;
    private static final int MAX_FILE_CHARS = 50000;
    private static final List<String> ALLOWED_FILE_TYPES = Arrays.asList("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain");
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    // PII regex patterns (simplified)
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern API_KEY_PATTERN = Pattern.compile("sk-[a-zA-Z0-9]{16,}");
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,16}\\b");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("password|contraseña|clave", Pattern.CASE_INSENSITIVE);

    // Custom error codes
    public static class StrategyException extends RuntimeException {
        public final String code;
        public StrategyException(String code, String msg) { super(msg); this.code = code; }
    }
    public static class UnauthorizedException extends StrategyException {
        public UnauthorizedException() { super("ERR-06", "403 Forbidden"); }
    }
    public static class InputValidationException extends StrategyException {
        public InputValidationException(String msg) { super("ERR-01", msg); }
    }
    public static class PiiDetectedException extends StrategyException {
        public PiiDetectedException(String msg) { super("ERR-05", msg); }
    }
    public static class ProviderNotConfiguredException extends StrategyException {
        public ProviderNotConfiguredException() { super("ERR-07", "Proveedor IA no configurado"); }
    }
    public static class FileValidationException extends StrategyException {
        public FileValidationException(String msg) { super("ERR-08", msg); }
    }
    public static class ApprovalValidationException extends StrategyException {
        public ApprovalValidationException(String msg) { super("ERR-10", msg); }
    }
    public static class SelfApprovalException extends StrategyException {
        public SelfApprovalException() { super("ERR-06", "No puedes aprobar tu propia estrategia"); }
    }
    public static class EditOwnershipException extends StrategyException {
        public EditOwnershipException() { super("ERR-11", "Solo puedes editar estrategias que tú mismo creaste."); }
    }
    public static class ExportFormatException extends StrategyException {
        public ExportFormatException(String format) { super("ERR-13", "Formato de exportación no soportado: " + format); }
    }

    public record StrategyVersionDeleteResult(boolean deleted, boolean strategyDeleted) {}

    private record StrategyGenerationCommand(
            String inputText,
            String systemType,
            String stack,
            String[] nfrs,
            String[] constraints
    ) {
        static StrategyGenerationCommand from(StrategyGenerationRequest request) {
            return new StrategyGenerationCommand(
                    request.getInputText(),
                    request.getSystemType(),
                    request.getStack(),
                    request.getNfrs(),
                    request.getConstraints()
            );
        }
    }

    private void validatePreconditions(StrategyGenerationRequest request, Principal principal) {
        // PRE-01: Auth (should be enforced by Spring Security)
        if (principal == null || principal.getName() == null) throw new UnauthorizedException();
        // PRE-02: Role check (DB roles: ANALISTA, LIDER DE PRUEBAS, ADMIN, SUPER-ADMIN)
        if (!hasAnyRole("ANALYST", "ANALISTA", "QA_LEAD", "LIDER DE PRUEBAS", "ADMIN", "SUPER-ADMIN")) throw new UnauthorizedException();
        // PRE-03: Provider check (stub, should check org/provider config)
        // TODO: Implement real provider check
        // PRE-04/PRE-05: input validation
        String input = request.getInputText();
        if (strategyIngestionService != null) {
            strategyIngestionService.validateInputText(input);
        } else {
            if (!StringUtils.hasText(input)) throw new InputValidationException("El campo de entrada es obligatorio");
            int len = input.trim().length();
            if (len < MIN_INPUT_CHARS)
                throw new InputValidationException("El input tiene " + len + " caracteres, mínimo requerido: " + MIN_INPUT_CHARS);
            if (len > MAX_INPUT_CHARS)
                throw new InputValidationException("El input supera el máximo permitido de " + MAX_INPUT_CHARS + " caracteres");
        }
        // PRE-06: PII detection
        String piiType = detectPii(input);
        if (piiType != null) {
            audit(null, "PII_BLOCKED", principal.getName(), "PII detectado: " + piiType);
            throw new PiiDetectedException("El input contiene datos sensibles detectados: " + piiType);
        }
        // PRE-07: file validation + text extraction (if present)
        MultipartFile file = request.getInputFile();
        if (file != null && !file.isEmpty()) {
            if (strategyIngestionService != null) {
                String extracted = strategyIngestionService.validateAndExtractFile(file);
                if (StringUtils.hasText(extracted)) {
                    request.setInputText(input + "\n\n[CONTEXTO_ADJUNTO]\n" + extracted);
                }
            } else {
                if (!ALLOWED_FILE_TYPES.contains(file.getContentType()))
                    throw new FileValidationException("Formato de archivo no permitido: " + file.getContentType());
                if (file.getSize() > MAX_FILE_SIZE)
                    throw new FileValidationException("El archivo supera el tamaño máximo permitido");
            }
        }
    }

    private String detectPii(String input) {
        if (sensitiveDataDetectorService != null) {
            return sensitiveDataDetectorService.detectFirstType(input);
        }
        // fallback (legacy / unit-test context without Spring)
        if (EMAIL_PATTERN.matcher(input).find()) return "email";
        if (API_KEY_PATTERN.matcher(input).find()) return "API key/token";
        if (CARD_PATTERN.matcher(input).find()) return "número de tarjeta";
        if (PASSWORD_PATTERN.matcher(input).find()) return "palabra clave/password";
        return null;
    }

    private void audit(Long strategyId, String action, String user, String details) {
        if (strategyAuditService != null) {
            strategyAuditService.record(strategyId, action, user, details);
            return;
        }
        // fallback (legacy / unit-test context without Spring)
        StrategyAudit audit = new StrategyAudit();
        audit.setStrategyId(strategyId);
        audit.setAction(action);
        audit.setUser(user);
        audit.setDetails(details);
        audit.setTimestamp(new Date());
        auditRepository.save(audit);
    }

    private String resolveOrganizationId(Principal principal) {
        if (principal == null || !StringUtils.hasText(principal.getName())) {
            throw new UnauthorizedException();
        }

        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        if (!principal.getName().equalsIgnoreCase(currentUser.getEmail())) {
            throw new IllegalOperationException("El usuario autenticado no coincide con el contexto de seguridad actual");
        }

        Organization organization = currentUser.getDefaultOrganization();
        if (organization == null || !StringUtils.hasText(organization.getId())) {
            throw new IllegalOperationException("El usuario autenticado no tiene organización por defecto");
        }

        return organization.getId();
    }

    private Optional<Strategy> findStrategyInCurrentOrganization(Long id, Principal principal) {
        return strategyRepository.findByIdAndOrgId(id, resolveOrganizationId(principal));
    }

    private boolean canEditForeignStrategies() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }

        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String value = authority.getAuthority();
            if ("ROLE_QA_LEAD".equals(value) || "ROLE_LIDER DE PRUEBAS".equals(value)
                || "ROLE_ADMIN".equals(value) || "ROLE_SUPER-ADMIN".equals(value)
                || "QA_LEAD".equals(value) || "LIDER DE PRUEBAS".equals(value)
                || "ADMIN".equals(value) || "SUPER-ADMIN".equals(value)) {
                return true;
            }
        }

        return false;
    }

    private boolean hasAnyRole(String... roles) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }

        Set<String> accepted = new HashSet<>();
        for (String role : roles) {
            accepted.add(role);
            accepted.add("ROLE_" + role);
        }

        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (accepted.contains(authority.getAuthority())) {
                return true;
            }
        }

        return false;
    }

    private Map<String, Object> buildPayload(StrategyGenerationCommand command) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("inputText", command.inputText());
        payload.put("systemType", command.systemType());
        payload.put("stack", command.stack());
        payload.put("nfrs", command.nfrs());
        payload.put("constraints", command.constraints());
        return payload;
    }

    private Strategy persistStrategy(StrategyGenerationCommand command, String createdBy, String organizationId, String n8nResult) {
        Strategy entity = new Strategy();
        entity.setStatus("GENERATED");
        entity.setVersion(1);
        entity.setCreatedBy(createdBy);
        entity.setOrgId(organizationId);
        entity.setInputText(command.inputText());
        entity.setSystemType(command.systemType());
        entity.setStack(command.stack());
        try {
            entity.setNfrs(objectMapper.writeValueAsString(command.nfrs()));
            entity.setConstraints(objectMapper.writeValueAsString(command.constraints()));
        } catch (Exception e) {
            entity.setNfrs("[]");
            entity.setConstraints("[]");
        }
        entity.setOutput(n8nResult);
        entity.setCreatedAt(new Date());
        entity.setUpdatedAt(new Date());
        entity.setCoveragePct(extractCoveragePctFromJson(n8nResult));
        entity = strategyRepository.save(entity);
        if (strategyVersionService != null) {
            strategyVersionService.saveVersionSnapshot(entity);
        }
        return entity;
    }

    private StrategyJobResponse toJobResponse(StrategyGenerationJob job) {
        StrategyJobResponse response = new StrategyJobResponse();
        response.setJobId(job.getId());
        response.setStatus(job.getStatus());
        response.setProgressPct(job.getProgressPct());
        response.setCurrentStage(job.getCurrentStage());
        response.setStrategyId(job.getStrategyId());
        response.setErrorMessage(job.getErrorMessage());
        return response;
    }

    public StrategyJobResponse createGenerationJob(StrategyGenerationRequest request, Principal principal) {
        validatePreconditions(request, principal);

        String createdBy = principal.getName();
        String organizationId = resolveOrganizationId(principal);
        StrategyGenerationCommand command = StrategyGenerationCommand.from(request);

        StrategyGenerationJob job = new StrategyGenerationJob();
        job.setStatus("QUEUED");
        job.setCreatedBy(createdBy);
        job.setOrgId(organizationId);
        job.setProgressPct(0);
        job.setCurrentStage("QUEUED");
        job = strategyGenerationJobRepository.save(job);

        audit(null, "JOB_CREATED", createdBy, "Job de generacion creado: " + job.getId());

        String jobId = job.getId();
        CompletableFuture.runAsync(() -> processGenerationJob(jobId, command, createdBy, organizationId), strategyTaskExecutor);

        return toJobResponse(job);
    }

    public StrategyJobResponse getGenerationJob(String jobId, Principal principal) {
        if (principal == null || !StringUtils.hasText(principal.getName())) {
            throw new UnauthorizedException();
        }

        Optional<StrategyGenerationJob> jobOptional = strategyGenerationJobRepository.findById(jobId);
        if (jobOptional.isEmpty()) {
            return null;
        }

        StrategyGenerationJob job = jobOptional.get();
        if (!principal.getName().equalsIgnoreCase(job.getCreatedBy())) {
            throw new UnauthorizedException();
        }

        return toJobResponse(job);
    }

    private void processGenerationJob(String jobId, StrategyGenerationCommand command, String createdBy, String organizationId) {
        Optional<StrategyGenerationJob> jobOptional = strategyGenerationJobRepository.findById(jobId);
        if (jobOptional.isEmpty()) {
            return;
        }

        StrategyGenerationJob job = jobOptional.get();
        try {
            job.setStatus("RUNNING");
            job.setProgressPct(25);
            job.setCurrentStage("CALLING_AI");
            strategyGenerationJobRepository.save(job);

            String n8nResult = n8nClient.generateStrategy(buildPayload(command));

            job.setProgressPct(75);
            job.setCurrentStage("PERSISTING_RESULT");
            strategyGenerationJobRepository.save(job);

            Strategy strategy = persistStrategy(command, createdBy, organizationId, n8nResult);
            audit(strategy.getId(), "CREATE", createdBy, "Nueva estrategia creada");

            job.setStatus("COMPLETED");
            job.setProgressPct(100);
            job.setCurrentStage("COMPLETED");
            job.setStrategyId(strategy.getId());
            job.setCompletedAt(new Date());
            strategyGenerationJobRepository.save(job);
        } catch (Exception ex) {
            job.setStatus("FAILED");
            job.setProgressPct(100);
            job.setCurrentStage("FAILED");
            job.setErrorMessage(ex.getMessage());
            job.setCompletedAt(new Date());
            strategyGenerationJobRepository.save(job);
            audit(null, "JOB_FAILED", createdBy, "Job de generacion fallido: " + ex.getMessage());
        }
    }

    public StrategyResponse generateStrategy(StrategyGenerationRequest request, Principal principal) {
        // Validate preconditions (non-transactional, should fail immediately)
        validatePreconditions(request, principal);
        
        // DB operations after validation passes
        return executeGeneration(request, principal);
    }
    
    @Transactional
    private StrategyResponse executeGeneration(StrategyGenerationRequest request, Principal principal) {
        String organizationId = resolveOrganizationId(principal);
        String createdBy = principal != null ? principal.getName() : "user";
        StrategyGenerationCommand command = StrategyGenerationCommand.from(request);
        String n8nResult = n8nClient.generateStrategy(buildPayload(command));
        Strategy entity = persistStrategy(command, createdBy, organizationId, n8nResult);
        StrategyResponse resp = toResponse(entity);
        audit(entity.getId(), "CREATE", entity.getCreatedBy(), "Nueva estrategia creada");
        return resp;
    }

    @Transactional
    public List<StrategyResponse> listStrategies(Principal principal) {
        List<Strategy> entities = strategyRepository.findAllByOrgIdOrderByUpdatedAtDesc(resolveOrganizationId(principal));
        List<StrategyResponse> result = new ArrayList<>();
        for (Strategy s : entities) result.add(toResponse(s));
        return result;
    }

    @Transactional
    public StrategyResponse getStrategy(Long id, Principal principal) {
        return findStrategyInCurrentOrganization(id, principal).map(this::toResponse).orElse(null);
    }

    @Transactional
    public StrategyResponse editStrategy(Long id, StrategyGenerationRequest req, Principal principal) {
        Optional<Strategy> opt = findStrategyInCurrentOrganization(id, principal);
        if (opt.isEmpty()) return null;
        if (!StringUtils.hasText(req.getInputText())) {
            throw new IllegalArgumentException(
                messageSource.getMessage("strategy.inputText.required", null, LocaleContextHolder.getLocale()));
        }
        Strategy entity = opt.get();
        String requester = principal != null ? principal.getName() : null;
        if (StringUtils.hasText(requester)
            && !requester.equalsIgnoreCase(entity.getCreatedBy())
            && !canEditForeignStrategies()) {
            throw new EditOwnershipException();
        }
        entity.setStatus("GENERATED");
        entity.setInputText(req.getInputText());
        entity.setSystemType(req.getSystemType());
        entity.setStack(req.getStack());
        try {
            entity.setNfrs(objectMapper.writeValueAsString(req.getNfrs()));
            entity.setConstraints(objectMapper.writeValueAsString(req.getConstraints()));
        } catch (Exception e) {
            entity.setNfrs("[]");
            entity.setConstraints("[]");
        }
        if (req.getOutput() != null) {
            entity.setOutput(req.getOutput());
        }
        entity.setVersion(entity.getVersion() == null ? 1 : entity.getVersion() + 1);
        entity.setUpdatedAt(new Date());
        entity = strategyRepository.save(entity);
        if (strategyVersionService != null) {
            strategyVersionService.saveVersionSnapshot(entity);
        }
        StrategyResponse resp = toResponse(entity);
        audit(entity.getId(), "EDIT", entity.getCreatedBy(), "Estrategia editada");
        return resp;
    }

    @Transactional(readOnly = true)
    public List<StrategyVersionResponse> getVersions(Long id, boolean includeArchived, Principal principal) {
        if (strategyVersionService == null) {
            return new ArrayList<>();
        }
        if (findStrategyInCurrentOrganization(id, principal).isEmpty()) {
            return null;
        }
        return strategyVersionService.getVersions(id, resolveOrganizationId(principal), includeArchived);
    }

    @Transactional(readOnly = true)
    public StrategyVersionResponse getVersion(Long id, Integer version, Principal principal) {
        if (strategyVersionService == null) {
            return null;
        }
        if (findStrategyInCurrentOrganization(id, principal).isEmpty()) {
            return null;
        }
        return strategyVersionService.getVersion(id, version, resolveOrganizationId(principal));
    }

    @Transactional
    public StrategyVersionDeleteResult deleteVersion(Long id, Integer version, String user, Principal principal) {
        if (strategyVersionService == null) {
            return new StrategyVersionDeleteResult(false, false);
        }

        Optional<Strategy> strategy = findStrategyInCurrentOrganization(id, principal);
        if (strategy.isEmpty()) {
            return new StrategyVersionDeleteResult(false, false);
        }

        String orgId = resolveOrganizationId(principal);
        Strategy current = strategy.get();
        boolean deletingActiveVersion = Objects.equals(current.getVersion(), version);

        boolean deleted = strategyVersionService.deleteVersion(id, version, orgId);
        if (deleted) {
            List<StrategyVersionResponse> remainingVersions = strategyVersionService.getVersions(id, orgId, true);
            if (remainingVersions.isEmpty()) {
                strategyRepository.delete(current);
                audit(id, "DELETE", user, "Estrategia eliminada al borrar su última versión");
                return new StrategyVersionDeleteResult(true, true);
            }

            if (deletingActiveVersion) {
                StrategyVersionResponse newActive = remainingVersions.get(0);
                current.setVersion(newActive.getVersion());
                current.setStatus(newActive.getStatus());
                current.setInputText(newActive.getInputText());
                current.setSystemType(newActive.getSystemType());
                current.setStack(newActive.getStack());
                try {
                    current.setNfrs(objectMapper.writeValueAsString(newActive.getNfrs()));
                    current.setConstraints(objectMapper.writeValueAsString(newActive.getConstraints()));
                } catch (Exception e) {
                    current.setNfrs("[]");
                    current.setConstraints("[]");
                }
                current.setOutput(newActive.getOutput());
                current.setUpdatedAt(new Date());
                strategyRepository.save(current);
            }
            audit(id, "VERSION_DELETE", user, "Version " + version + " eliminada");
        }
        return new StrategyVersionDeleteResult(deleted, false);
    }

    @Transactional
    public void deleteStrategy(Long id, String user, Principal principal) {
        Optional<Strategy> strategy = findStrategyInCurrentOrganization(id, principal);
        if (strategy.isEmpty()) {
            return;
        }
        strategyRepository.delete(strategy.get());
        audit(id, "DELETE", user, "Estrategia eliminada");
    }

    public record StrategyExportResult(String fileName, String contentType, byte[] data) {}

    @Transactional
    public StrategyExportResult exportStrategy(Long id, String format, String requester, Principal principal) {
        Optional<Strategy> opt = findStrategyInCurrentOrganization(id, principal);
        if (opt.isEmpty()) {
            return null;
        }

        Strategy entity = opt.get();
        String normalized = normalizeExportFormat(format);

        byte[] content;
        String contentType;
        String extension;

        switch (normalized) {
            case "md" -> {
                content = buildStrategyMarkdown(entity).getBytes(StandardCharsets.UTF_8);
                contentType = "text/markdown; charset=UTF-8";
                extension = "md";
            }
            case "pdf" -> {
                content = buildPdf(entity);
                contentType = "application/pdf";
                extension = "pdf";
            }
            case "docx" -> {
                content = buildDocx(entity);
                contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
                extension = "docx";
            }
            default -> throw new ExportFormatException(format);
        }

        audit(entity.getId(), "EXPORT", requester, "Estrategia exportada en formato " + extension);
        return new StrategyExportResult("strategy-" + entity.getId() + "-v" + entity.getVersion() + "." + extension, contentType, content);
    }

    private String normalizeExportFormat(String format) {
        if (!StringUtils.hasText(format)) {
            return "md";
        }
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if ("markdown".equals(normalized)) {
            return "md";
        }
        return normalized;
    }

    // ── helpers: markdown extraction ────────────────────────────────────────

    private String buildStrategyMarkdown(Strategy entity) {
        return resolveDocumentMarkdown(entity);
    }

    private String resolveDocumentMarkdown(Strategy entity) {
        if (StringUtils.hasText(entity.getOutput())) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> root = objectMapper.readValue(entity.getOutput(), Map.class);
                Object strat = root.get("strategy");
                if (strat instanceof Map<?, ?> sm) {
                    Object md = sm.get("documento_markdown");
                    if (md instanceof String s && StringUtils.hasText(s)) return s;
                }
                Object md = root.get("documento_markdown");
                if (md instanceof String s && StringUtils.hasText(s)) return s;
            } catch (Exception ignored) {}
        }
        return buildFallbackMarkdown(entity);
    }

    private String buildFallbackMarkdown(Strategy entity) {
        String[] nfrsArr = safeJsonStringArray(entity.getNfrs());
        String[] consArr = safeJsonStringArray(entity.getConstraints());
        String fmtDate = new SimpleDateFormat("dd/MM/yyyy HH:mm").format(
                entity.getCreatedAt() != null ? entity.getCreatedAt() : new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("# Estrategia de Pruebas de Software\n\n");
        sb.append("**Sistema:** ").append(entity.getSystemType())
          .append("  |  **Version:** ").append(entity.getVersion())
          .append("  |  **Estado:** ").append(translateStatus(entity.getStatus()))
          .append("  |  **Fecha:** ").append(fmtDate).append("\n\n---\n\n");
        sb.append("## Descripcion\n\n");
        sb.append(StringUtils.hasText(entity.getInputText()) ? entity.getInputText() : "Sin descripcion").append("\n\n");
        if (nfrsArr.length > 0) {
            sb.append("## NFRs\n\n");
            for (String n : nfrsArr) sb.append("- ").append(n).append("\n");
            sb.append("\n");
        }
        if (consArr.length > 0) {
            sb.append("## Restricciones\n\n");
            for (String c : consArr) sb.append("- ").append(c).append("\n");
            sb.append("\n");
        }
        sb.append("## Resultado\n\n");
        sb.append(StringUtils.hasText(entity.getOutput()) ? entity.getOutput() : "Sin salida generada");
        sb.append("\n\n---\n\n## Metadatos\n\n");
        sb.append("- **ID:** ").append(entity.getId()).append("\n");
        sb.append("- **Creado por:** ").append(entity.getCreatedBy()).append("\n");
        sb.append("- **Organizacion:** ").append(entity.getOrgId()).append("\n");
        sb.append("- **Stack:** ").append(entity.getStack()).append("\n");
        return sb.toString();
    }

    private String translateStatus(String status) {
        if (status == null) return "";
        return switch (status) {
            case "GENERATED" -> "Generada";
            default -> status;
        };
    }

    private String[] safeJsonStringArray(String json) {
        if (!StringUtils.hasText(json)) return new String[0];
        try { return objectMapper.readValue(json, String[].class); }
        catch (Exception e) { return new String[]{json}; }
    }

    /** Remove common inline markdown marks from a string. */
    private String stripMd(String text) {
        if (text == null) return "";
        return text.replaceAll("\\*\\*(.*?)\\*\\*", "$1")
                   .replaceAll("\\*(.*?)\\*", "$1")
                   .replaceAll("__(.*?)__", "$1")
                   .replaceAll("`(.*?)`", "$1")
                   .replaceAll("\\[([^]]+)]\\([^)]+\\)", "$1");
    }

    // ── DOCX professional renderer ───────────────────────────────────────────

    private byte[] buildDocx(Strategy entity) {
        String markdown = resolveDocumentMarkdown(entity);
        String[] nfrsArr = safeJsonStringArray(entity.getNfrs());
        String[] consArr = safeJsonStringArray(entity.getConstraints());
        String fmtDate = new SimpleDateFormat("dd/MM/yyyy").format(
                entity.getCreatedAt() != null ? entity.getCreatedAt() : new Date());
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // ── cover title
            XWPFParagraph titleP = doc.createParagraph();
            titleP.setAlignment(ParagraphAlignment.CENTER);
            titleP.setSpacingAfter(60);
            XWPFRun titleR = titleP.createRun();
            titleR.setFontFamily("Calibri");
            titleR.setFontSize(22);
            titleR.setBold(true);
            titleR.setColor("1F3864");
            titleR.setText("Estrategia de Pruebas de Software");
            // ── subtitle / metadata line
            XWPFParagraph metaP = doc.createParagraph();
            metaP.setAlignment(ParagraphAlignment.CENTER);
            metaP.setSpacingAfter(40);
            XWPFRun metaR = metaP.createRun();
            metaR.setFontFamily("Calibri");
            metaR.setFontSize(9);
            metaR.setColor("555555");
            String metaLine = "Sistema: " + entity.getSystemType()
                    + "  |  Version: " + entity.getVersion()
                    + "  |  Estado: " + translateStatus(entity.getStatus())
                    + "  |  Fecha: " + fmtDate
                    + "  |  Creado por: " + entity.getCreatedBy();
            if (nfrsArr.length > 0) metaLine += "\nNFRs: " + String.join(", ", nfrsArr);
            if (consArr.length > 0) metaLine += "\nRestricciones: " + String.join(", ", consArr);
            metaR.setText(metaLine);
            // ── parse markdown
            String[] lines = markdown.split("\\r?\\n");
            List<String> tableBuffer = new ArrayList<>();
            boolean inTable = false;
            for (String raw : lines) {
                if (raw.startsWith("|")) {
                    inTable = true;
                    tableBuffer.add(raw);
                    continue;
                } else if (inTable) {
                    flushDocxTable(doc, tableBuffer);
                    tableBuffer.clear();
                    inTable = false;
                }
                if (raw.startsWith("# ")) {
                    addDocxHeading(doc, raw.substring(2).trim(), 1);
                } else if (raw.startsWith("## ")) {
                    addDocxHeading(doc, raw.substring(3).trim(), 2);
                } else if (raw.startsWith("### ")) {
                    addDocxHeading(doc, raw.substring(4).trim(), 3);
                } else if (raw.startsWith("#### ")) {
                    addDocxHeading(doc, raw.substring(5).trim(), 3);
                } else if (raw.startsWith("- ") || raw.startsWith("* ")) {
                    XWPFParagraph p = doc.createParagraph();
                    p.setIndentationLeft(360);
                    p.setSpacingAfter(20);
                    XWPFRun r = p.createRun();
                    r.setFontFamily("Calibri");
                    r.setFontSize(10);
                    r.setText("\u2022 " + stripMd(raw.substring(2).trim()));
                } else if (raw.startsWith("> ")) {
                    XWPFParagraph p = doc.createParagraph();
                    p.setIndentationLeft(360);
                    p.setSpacingAfter(20);
                    XWPFRun r = p.createRun();
                    r.setFontFamily("Calibri");
                    r.setFontSize(9);
                    r.setItalic(true);
                    r.setColor("666666");
                    r.setText(stripMd(raw.substring(2).trim()));
                } else if (raw.trim().equals("---")) {
                    XWPFParagraph p = doc.createParagraph();
                    p.setSpacingBefore(80);
                    p.setSpacingAfter(80);
                    XWPFRun r = p.createRun();
                    r.setFontFamily("Calibri");
                    r.setFontSize(7);
                    r.setColor("AAAAAA");
                    r.setText("_______________________________________________________________");
                } else if (raw.trim().isEmpty()) {
                    XWPFParagraph p = doc.createParagraph();
                    p.setSpacingAfter(40);
                } else {
                    XWPFParagraph p = doc.createParagraph();
                    p.setSpacingAfter(40);
                    addDocxInlineRuns(p, raw.trim());
                }
            }
            if (inTable && !tableBuffer.isEmpty()) flushDocxTable(doc, tableBuffer);
            doc.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalOperationException("No se pudo generar DOCX para la estrategia");
        }
    }

    private void addDocxHeading(XWPFDocument doc, String text, int level) {
        int[] sizes   = {0, 15, 13, 11};
        String[] colors = {"000000", "1F3864", "2E5090", "366092"};
        int spBefore = level == 1 ? 300 : level == 2 ? 200 : 120;
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(spBefore);
        p.setSpacingAfter(60);
        XWPFRun r = p.createRun();
        r.setFontFamily("Calibri");
        r.setFontSize(sizes[level]);
        r.setBold(true);
        r.setColor(colors[level]);
        r.setText(stripMd(text));
    }

    private void addDocxInlineRuns(XWPFParagraph p, String text) {
        String[] parts = text.split("\\*\\*", -1);
        boolean bold = false;
        for (String part : parts) {
            if (!part.isEmpty()) {
                String clean = part.replaceAll("\\*(.*?)\\*", "$1")
                                   .replaceAll("`(.*?)`", "$1")
                                   .replaceAll("\\[([^]]+)]\\([^)]+\\)", "$1");
                if (!clean.isEmpty()) {
                    XWPFRun r = p.createRun();
                    r.setFontFamily("Calibri");
                    r.setFontSize(10);
                    r.setBold(bold);
                    r.setColor("222222");
                    r.setText(clean);
                }
            }
            bold = !bold;
        }
    }

    private void flushDocxTable(XWPFDocument doc, List<String> tableLines) {
        // 1. Parse rows, skip separator rows, strip empty cells from leading/trailing pipes
        List<List<String>> rows = new ArrayList<>();
        for (String line : tableLines) {
            String trimmed = line.trim();
            if (trimmed.replaceAll("[\\-|: ]", "").isEmpty()) continue;
            List<String> cells = new ArrayList<>();
            for (String p : trimmed.split("\\|", -1)) {
                String c = stripMd(p.trim());
                if (!c.isEmpty()) cells.add(c); // strips leading/trailing pipe artifacts
            }
            if (!cells.isEmpty()) rows.add(cells);
        }
        if (rows.isEmpty()) return;

        // 2. Canonical column count from header row; normalize all rows to match
        int cols = rows.get(0).size();
        for (List<String> row : rows) {
            while (row.size() < cols) row.add("");
            while (row.size() > cols) {
                String extra = row.remove(row.size() - 1);
                String last  = row.get(cols - 1);
                row.set(cols - 1, last.isEmpty() ? extra : last + " " + extra);
            }
        }

        // 3. Create table with correct number of columns
        XWPFTable table = doc.createTable(rows.size(), cols);

        // 4. Fill rows and apply styling
        for (int ri = 0; ri < rows.size(); ri++) {
            List<String> cells = rows.get(ri);
            XWPFTableRow row     = table.getRow(ri);
            boolean      isHeader = (ri == 0);
            for (int ci = 0; ci < cols; ci++) {
                String       text = cells.get(ci);
                XWPFTableCell cell = row.getCell(ci);
                if (cell == null) cell = row.createCell();
                // Apply cell background
                if (isHeader)
                    cell.setColor("1F3864");        // dark navy header
                else if (ri % 2 == 1)
                    cell.setColor("EDF2FA");        // light blue alternating row
                // Build paragraph + run
                cell.removeParagraph(0);
                XWPFParagraph cp = cell.addParagraph();
                cp.setSpacingBefore(20);
                cp.setSpacingAfter(20);
                XWPFRun cr = cp.createRun();
                cr.setFontFamily("Calibri");
                cr.setFontSize(9);
                cr.setBold(isHeader);
                if (isHeader) cr.setColor("FFFFFF");
                cr.setText(text);
            }
        }

        XWPFParagraph spacer = doc.createParagraph();
        spacer.setSpacingAfter(80);
    }

    // ── PDF professional renderer ─────────────────────────────────────────────

    private byte[] buildPdf(Strategy entity) {
        String markdown = resolveDocumentMarkdown(entity);
        String[] nfrsArr = safeJsonStringArray(entity.getNfrs());
        String[] consArr = safeJsonStringArray(entity.getConstraints());
        String fmtDate = new SimpleDateFormat("dd/MM/yyyy").format(
                entity.getCreatedAt() != null ? entity.getCreatedAt() : new Date());
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            final float MARGIN = 65f;
            final float PAGE_H = PDRectangle.LETTER.getHeight();
            final float TEXT_W = PDRectangle.LETTER.getWidth() - 2 * MARGIN;
            final float TOP_Y  = PAGE_H - MARGIN;
            final float BOT_Y  = MARGIN + 15f;
            PDPage[] pg = {new PDPage(PDRectangle.LETTER)};
            doc.addPage(pg[0]);
            PDPageContentStream[] cs = {new PDPageContentStream(doc, pg[0])};
            float[] y = {TOP_Y};
            // ── cover header
            pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN,
                    PDType1Font.HELVETICA_BOLD, 16f, "Estrategia de Pruebas de Software", 0f);
            String sub = pdfFix("Sistema: " + entity.getSystemType()
                    + "  |  Version: " + entity.getVersion()
                    + "  |  Estado: " + translateStatus(entity.getStatus())
                    + "  |  Fecha: " + fmtDate
                    + "  |  Creado por: " + entity.getCreatedBy());
            pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN,
                    PDType1Font.HELVETICA_OBLIQUE, 8f, sub, 3f);
            if (nfrsArr.length > 0 || consArr.length > 0) {
                String nfrLine  = nfrsArr.length > 0 ? "NFRs: " + String.join(", ", nfrsArr) : "";
                String conLine  = consArr.length > 0 ? "Restricciones: " + String.join(", ", consArr) : "";
                String badge = nfrLine + (nfrLine.isEmpty() || conLine.isEmpty() ? "" : "  |  ") + conLine;
                for (String bl : pdfWrap(pdfFix(badge), (int)(TEXT_W / 4.5f)))
                    pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, PDType1Font.HELVETICA_OBLIQUE, 7.5f, bl, 0f);
            }
            y[0] -= 4f;
            pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, PDType1Font.HELVETICA, 7f,
                    "_______________________________________________________________", 0f);
            y[0] -= 6f;
            // ── markdown body
            String[] lines = markdown.split("\\r?\\n");
            List<String[]> tableBuffer = new ArrayList<>();
            boolean inTable = false;
            for (String raw : lines) {
                if (raw.startsWith("|")) {
                    inTable = true;
                    tableBuffer.add(raw.split("\\|", -1));
                    continue;
                } else if (inTable) {
                    pdfFlushTable(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, TEXT_W, tableBuffer);
                    tableBuffer.clear();
                    inTable = false;
                }
                PDFont   font;
                float    size;
                float    spBefore;
                String   text;
                if (raw.startsWith("# ")) {
                    font = PDType1Font.HELVETICA_BOLD;    size = 13f; spBefore = 10f;
                    text = pdfFix(stripMd(raw.substring(2).trim()));
                } else if (raw.startsWith("## ")) {
                    font = PDType1Font.HELVETICA_BOLD;    size = 11f; spBefore = 7f;
                    text = pdfFix(stripMd(raw.substring(3).trim()));
                } else if (raw.startsWith("### ") || raw.startsWith("#### ")) {
                    int off = raw.startsWith("#### ") ? 5 : 4;
                    font = PDType1Font.HELVETICA_BOLD;    size = 10f; spBefore = 5f;
                    text = pdfFix(stripMd(raw.substring(off).trim()));
                } else if (raw.startsWith("- ") || raw.startsWith("* ")) {
                    font = PDType1Font.HELVETICA;         size = 8.5f; spBefore = 0f;
                    text = pdfFix(stripMd("  * " + raw.substring(2).trim()));
                } else if (raw.startsWith("> ")) {
                    font = PDType1Font.HELVETICA_OBLIQUE; size = 8f;  spBefore = 0f;
                    text = pdfFix(stripMd("  " + raw.substring(2).trim()));
                } else if (raw.trim().equals("---")) {
                    y[0] -= 4f;
                    pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, PDType1Font.HELVETICA, 7f,
                            "_______________________________________________________________", 0f);
                    y[0] -= 4f;
                    continue;
                } else if (raw.trim().isEmpty()) {
                    y[0] -= 4f;
                    continue;
                } else {
                    font = PDType1Font.HELVETICA; size = 9f; spBefore = 0.5f;
                    text = pdfFix(stripMd(raw.trim()));
                }
                int maxChars = Math.max(10, (int)(TEXT_W / (size * 0.50f)));
                List<String> wrapped = pdfWrap(text, maxChars);
                for (int wi = 0; wi < wrapped.size(); wi++)
                    pdfLine(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, font, size, wrapped.get(wi), wi == 0 ? spBefore : 0f);
            }
            if (inTable && !tableBuffer.isEmpty())
                pdfFlushTable(doc, cs, pg, y, TOP_Y, BOT_Y, MARGIN, TEXT_W, tableBuffer);
            cs[0].close();
            doc.save(os);
            return os.toByteArray();
        } catch (Exception ex) {
            throw new IllegalOperationException("No se pudo generar PDF para la estrategia");
        }
    }

    private void pdfLine(PDDocument doc, PDPageContentStream[] cs, PDPage[] pg,
                         float[] y, float topY, float botY, float margin,
                         PDFont font, float size, String text, float spaceBefore) throws Exception {
        float lineH = size + 3.5f;
        if (y[0] - spaceBefore - lineH < botY) {
            cs[0].close();
            pg[0] = new PDPage(PDRectangle.LETTER);
            doc.addPage(pg[0]);
            cs[0] = new PDPageContentStream(doc, pg[0]);
            y[0] = topY;
        }
        if (spaceBefore > 0f) y[0] -= spaceBefore;
        y[0] -= lineH;
        cs[0].setNonStrokingColor(0f, 0f, 0f);
        cs[0].beginText();
        cs[0].setFont(font, size);
        cs[0].newLineAtOffset(margin, y[0]);
        cs[0].showText(text == null ? "" : text);
        cs[0].endText();
    }

    private void pdfFlushTable(PDDocument doc, PDPageContentStream[] cs, PDPage[] pg,
                                float[] y, float topY, float botY, float margin,
                                float textW, List<String[]> rawRows) throws Exception {
        final float CELL_PAD_L = 4f;   // Left inner padding per cell
        final float CELL_PAD_R = 3f;   // Right inner padding per cell
        final float CELL_FONT  = 7f;   // Font size inside cells
        final float CHAR_W     = 4.2f; // Conservative avg char width for Helvetica 7pt
        final float LINE_H     = 8f;   // Line height inside cell
        final float V_PAD      = 3.5f; // Vertical padding (top + bottom per cell)

        // ── 1. Parse rows: skip separator lines, strip empty cells from leading/trailing pipes ──
        List<List<String>> rows = new ArrayList<>();
        for (String[] parts : rawRows) {
            String joined = String.join("", parts);
            if (joined.replaceAll("[\\-|: ]", "").isEmpty()) continue;
            List<String> cells = new ArrayList<>();
            for (String p : parts) {
                String c = pdfFix(stripMd(p.trim()));
                if (!c.isEmpty()) cells.add(c);
            }
            if (!cells.isEmpty()) rows.add(cells);
        }
        if (rows.isEmpty()) return;

        // ── 2. Canonical column count = first (header) row; normalize all rows to match ──
        int cols = rows.get(0).size();
        for (List<String> row : rows) {
            while (row.size() < cols) row.add("");
            while (row.size() > cols) {
                String extra = row.remove(row.size() - 1);
                String last  = row.get(cols - 1);
                row.set(cols - 1, last.isEmpty() ? extra : last + " " + extra);
            }
        }

        // ── 3. Calculate column widths from content, scale to exactly textW ──
        float maxColW = textW * 0.55f;
        float minColW = Math.max(20f, textW / (cols * 4f));
        float[] colWidths = new float[cols];
        for (int ci = 0; ci < cols; ci++) {
            float best = minColW;
            for (List<String> row : rows) {
                float needed = row.get(ci).length() * CHAR_W + CELL_PAD_L + CELL_PAD_R;
                best = Math.max(best, Math.min(needed, maxColW));
            }
            colWidths[ci] = best;
        }
        float totalW = 0f;
        for (float w : colWidths) totalW += w;
        if (totalW > 0.01f) {
            float scale = textW / totalW;
            for (int i = 0; i < cols; i++) colWidths[i] *= scale;
        }
        // Fix rounding drift into last column
        float sum = 0f;
        for (int i = 0; i < cols - 1; i++) sum += colWidths[i];
        colWidths[cols - 1] = Math.max(minColW, textW - sum);

        // ── 4. Pre-wrap all cells into mutable lists; compute row heights ──
        List<List<List<String>>> wrappedRows = new ArrayList<>();
        List<Float> rowHeights = new ArrayList<>();
        for (List<String> row : rows) {
            List<List<String>> wrappedCells = new ArrayList<>();
            int maxLines = 1;
            for (int ci = 0; ci < cols; ci++) {
                float availW   = colWidths[ci] - CELL_PAD_L - CELL_PAD_R;
                int   maxChars = Math.max(3, (int) Math.floor(availW / CHAR_W));
                List<String> lines = new ArrayList<>(pdfWrap(row.get(ci), maxChars));
                wrappedCells.add(lines);
                maxLines = Math.max(maxLines, lines.size());
            }
            for (List<String> lines : wrappedCells) {
                while (lines.size() < maxLines) lines.add("");
            }
            wrappedRows.add(wrappedCells);
            rowHeights.add(V_PAD + maxLines * LINE_H + V_PAD);
        }

        // ── 5. Check if whole table fits; if not move to new page ──
        float totalTableH = 8f;
        for (float rh : rowHeights) totalTableH += rh;
        if (y[0] - totalTableH < botY) {
            cs[0].close();
            pg[0] = new PDPage(PDRectangle.LETTER);
            doc.addPage(pg[0]);
            cs[0] = new PDPageContentStream(doc, pg[0]);
            y[0] = topY;
        }

        y[0] -= 4f;
        float tableLeft  = margin;
        float tableRight = margin + textW;

        // ── 6. Render each row ──
        for (int ri = 0; ri < wrappedRows.size(); ri++) {
            float rowH = rowHeights.get(ri);
            float rowY = y[0] - rowH;

            // Per-row page break
            if (rowY < botY) {
                cs[0].close();
                pg[0] = new PDPage(PDRectangle.LETTER);
                doc.addPage(pg[0]);
                cs[0] = new PDPageContentStream(doc, pg[0]);
                y[0] = topY - 4f;
                rowY  = y[0] - rowH;
            }

            boolean isHeader = (ri == 0);
            List<List<String>> wrappedCells = wrappedRows.get(ri);

            // Background
            if (isHeader)
                cs[0].setNonStrokingColor(0.13f, 0.22f, 0.41f);
            else if (ri % 2 == 1)
                cs[0].setNonStrokingColor(0.93f, 0.95f, 0.98f);
            else
                cs[0].setNonStrokingColor(0.99f, 0.99f, 0.99f);
            cs[0].addRect(tableLeft, rowY, textW, rowH);
            cs[0].fill();

            // Horizontal borders
            cs[0].setStrokingColor(0.5f, 0.5f, 0.62f);
            cs[0].setLineWidth(0.4f);
            cs[0].moveTo(tableLeft, rowY + rowH);
            cs[0].lineTo(tableRight, rowY + rowH);
            cs[0].stroke();
            if (ri == wrappedRows.size() - 1) {
                cs[0].moveTo(tableLeft, rowY);
                cs[0].lineTo(tableRight, rowY);
                cs[0].stroke();
            }

            // Vertical borders: left outer + interior separators + right outer exactly at tableRight
            cs[0].moveTo(tableLeft, rowY);
            cs[0].lineTo(tableLeft, rowY + rowH);
            cs[0].stroke();
            float colX = tableLeft;
            for (int ci = 0; ci < cols - 1; ci++) {
                colX += colWidths[ci];
                cs[0].moveTo(colX, rowY);
                cs[0].lineTo(colX, rowY + rowH);
                cs[0].stroke();
            }
            cs[0].moveTo(tableRight, rowY);
            cs[0].lineTo(tableRight, rowY + rowH);
            cs[0].stroke();

            // Cell text
            float textColor = isHeader ? 1f : 0.08f;
            cs[0].setNonStrokingColor(textColor, textColor, textColor);
            colX = tableLeft;
            for (int ci = 0; ci < cols; ci++) {
                List<String> lines = wrappedCells.get(ci);
                PDFont f    = isHeader ? PDType1Font.HELVETICA_BOLD : PDType1Font.HELVETICA;
                float lineY = rowY + rowH - V_PAD - CELL_FONT;
                for (String ln : lines) {
                    if (ln != null && !ln.isEmpty()) {
                        cs[0].beginText();
                        cs[0].setFont(f, CELL_FONT);
                        cs[0].newLineAtOffset(colX + CELL_PAD_L, lineY);
                        cs[0].showText(ln);
                        cs[0].endText();
                    }
                    lineY -= LINE_H;
                }
                colX += colWidths[ci];
            }

            y[0] = rowY;
        }

        cs[0].setNonStrokingColor(0f, 0f, 0f);
        y[0] -= 6f;
    }

    private List<String> pdfWrap(String text, int maxChars) {
        // Always returns a mutable ArrayList (never List.of which is immutable)
        if (text == null || text.isEmpty()) {
            List<String> r = new ArrayList<>(); r.add(""); return r;
        }
        List<String> result = new ArrayList<>();
        String[] words = text.split(" ", -1);
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            // Hard-break single words that exceed maxChars (e.g. long codes, URLs)
            while (w.length() > maxChars) {
                if (line.length() > 0) { result.add(line.toString()); line = new StringBuilder(); }
                result.add(w.substring(0, maxChars));
                w = w.substring(maxChars);
            }
            if (line.length() + w.length() + (line.length() > 0 ? 1 : 0) > maxChars && line.length() > 0) {
                result.add(line.toString());
                line = new StringBuilder(w);
            } else {
                if (line.length() > 0) line.append(" ");
                line.append(w);
            }
        }
        if (line.length() > 0) result.add(line.toString());
        if (result.isEmpty()) result.add("");
        return result;
    }

    private String pdfFix(String input) {
        if (input == null) return "";
        return input
            .replace("\u00e1", "a").replace("\u00e9", "e").replace("\u00ed", "i")
            .replace("\u00f3", "o").replace("\u00fa", "u").replace("\u00fc", "u")
            .replace("\u00f1", "n").replace("\u00c1", "A").replace("\u00c9", "E")
            .replace("\u00cd", "I").replace("\u00d3", "O").replace("\u00da", "U")
            .replace("\u00dc", "U").replace("\u00d1", "N").replace("\u00bf", "?")
            .replace("\u00a1", "!").replace("\u2022", "*").replace("\u2019", "'")
            .replace("\u2018", "'").replace("\u201c", "\"").replace("\u201d", "\"")
            .replace("\u2013", "-").replace("\u2014", "--").replace("\u2026", "...")
            .replace("\u00ba", "o").replace("\u00aa", "a")
            .replace("\t", "  ")
            .replaceAll("[^\\x20-\\x7E]", "");
    }

    private String sanitizePdfText(String input) {
        return pdfFix(input);
    }

    private Integer extractCoveragePctFromJson(String json) {
        if (!StringUtils.hasText(json)) return null;
        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> root = objectMapper.readValue(json, java.util.Map.class);
            Object scoring = root.get("scoring");
            if (scoring instanceof java.util.Map) {
                @SuppressWarnings("unchecked")
                Object pct = ((java.util.Map<String, Object>) scoring).get("coverage_pct");
                if (pct instanceof Number) return ((Number) pct).intValue();
            }
            Object direct = root.get("coverage_pct");
            if (direct instanceof Number) return ((Number) direct).intValue();
        } catch (Exception ignored) {
        }
        return null;
    }

    private StrategyResponse toResponse(Strategy entity) {
        StrategyResponse resp = new StrategyResponse();
        resp.setId(entity.getId());
        resp.setStatus(entity.getStatus());
        resp.setVersion(entity.getVersion());
        resp.setCreatedBy(entity.getCreatedBy());
        resp.setOrgId(entity.getOrgId());
        resp.setInputText(entity.getInputText());
        resp.setSystemType(entity.getSystemType());
        resp.setStack(entity.getStack());
        try {
            resp.setNfrs(objectMapper.readValue(entity.getNfrs(), String[].class));
            resp.setConstraints(objectMapper.readValue(entity.getConstraints(), String[].class));
        } catch (Exception e) {
            resp.setNfrs(new String[0]);
            resp.setConstraints(new String[0]);
        }
        resp.setOutput(entity.getOutput());
        resp.setCreatedAt(entity.getCreatedAt());
        resp.setUpdatedAt(entity.getUpdatedAt());
        resp.setReviewedAt(entity.getReviewedAt());
        resp.setReviewedBy(entity.getReviewedBy());
        resp.setRejectionComment(entity.getRejectionComment());
        resp.setCoveragePct(resolveCoveragePct(entity));
        resp.setReviewOverdue(Boolean.FALSE);
        return resp;
    }

    private Integer resolveCoveragePct(Strategy entity) {
        if (entity.getCoveragePct() != null) {
            return entity.getCoveragePct();
        }
        return extractCoveragePctFromJson(entity.getOutput());
    }

}
