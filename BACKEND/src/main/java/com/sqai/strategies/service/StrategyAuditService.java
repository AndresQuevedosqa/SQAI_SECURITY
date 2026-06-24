package com.sqai.strategies.service;

import com.sqai.strategies.entity.StrategyAudit;
import com.sqai.strategies.repository.StrategyAuditRepository;
import org.springframework.stereotype.Service;

import java.util.Date;

/**
 * BE-07 — Servicio centralizado de registro de auditoría para el bounded context test-strategy.
 * Implementa el catálogo de 17 event_type documentado en Tech Spec sección 3.7.
 */
@Service
public class StrategyAuditService {

    // ── Catálogo de event_type (Tech Spec sección 3.7) ──────────────────────
    public static final String CREATE               = "CREATE";
    public static final String EDIT                = "EDIT";
    public static final String SUBMIT_REVIEW       = "SUBMIT_REVIEW";
    public static final String REVIEW              = "REVIEW";
    public static final String APPROVE             = "APPROVE";
    public static final String APPROVE_LOW_COVERAGE = "APPROVE_LOW_COVERAGE";
    public static final String REJECT              = "REJECT";
    public static final String DELETE              = "DELETE";
    public static final String EXPORT              = "EXPORT";
    public static final String COMMENT_ADDED       = "COMMENT_ADDED";
    public static final String PII_BLOCKED         = "PII_BLOCKED";
    public static final String SELF_APPROVAL_ATTEMPT = "SELF_APPROVAL_ATTEMPT";
    public static final String JOB_CREATED         = "JOB_CREATED";
    public static final String JOB_FAILED          = "JOB_FAILED";
    public static final String VERSION_ARCHIVED    = "VERSION_ARCHIVED";
    public static final String ACTION_REVIEW_REMINDER = "ACTION_REVIEW_REMINDER";
    public static final String STRATEGY_EXPIRED    = "STRATEGY_EXPIRED";
    // ────────────────────────────────────────────────────────────────────────

    private final StrategyAuditRepository auditRepository;

    public StrategyAuditService(StrategyAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    /**
     * Persists an audit entry for the given strategy.
     *
     * @param strategyId strategy owning this event (may be null for pre-creation events)
     * @param action     one of the event_type constants defined above
     * @param user       username/email of the actor
     * @param details    human-readable description of what happened
     */
    public void record(Long strategyId, String action, String user, String details) {
        StrategyAudit entry = new StrategyAudit();
        entry.setStrategyId(strategyId);
        entry.setAction(action);
        entry.setUser(user);
        entry.setDetails(details);
        entry.setTimestamp(new Date());
        auditRepository.save(entry);
    }
}
