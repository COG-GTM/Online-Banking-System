package com.userfront.erica;

import java.util.Collection;
import java.util.Date;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.userfront.dao.EricaAuditEventDao;
import com.userfront.domain.EricaAuditEvent;

/**
 * Writes Responsible AI audit events for Erica.
 * TODO(RAI): bind to the bank's sanctioned audit sink; the erica_audit_event table is the interim append-only store.
 */
@Service
public class EricaAuditService {

    public static final String SCHEMA_VERSION = "1.0";
    public static final String DISCLOSURE = "ERICA_VIRTUAL_ASSISTANT_NOT_A_PERSON";

    private static final Logger LOG = LoggerFactory.getLogger(EricaAuditService.class);

    private final EricaAuditEventDao auditEventDao;
    private final String salt;
    private final String modelInventoryId;

    public EricaAuditService(EricaAuditEventDao auditEventDao,
                             @Value("${erica.audit.hash-salt:erica-web}") String salt,
                             @Value("${erica.audit.model-inventory-id:TODO-RAI-MRM-INVENTORY-ID}") String modelInventoryId) {
        this.auditEventDao = auditEventDao;
        this.salt = salt;
        this.modelInventoryId = modelInventoryId;
    }

    public static String newCorrelationId() {
        return UUID.randomUUID().toString();
    }

    public EricaAuditEvent newEvent(String actionType, EricaIntent intent, String correlationId,
                                    String username, String sessionId) {
        EricaAuditEvent event = new EricaAuditEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setSchemaVersion(SCHEMA_VERSION);
        event.setTimestamp(new Date());
        event.setCorrelationId(correlationId);
        event.setCustomerRef(EricaRedactor.sha256(salt, username));
        event.setSessionRef(EricaRedactor.sha256(salt, sessionId));
        event.setChannel("web");
        event.setLocale("en-US");
        event.setActionType(actionType);
        event.setIntent(intent == null ? null : intent.name());
        event.setModelInventoryId(modelInventoryId);
        event.setModelName("erica-web-scripted-intents");
        event.setModelVersion("1.0.0");
        if (intent != null) {
            event.setPromptTemplateId(intent.templateId());
            event.setPromptTemplateVersion("1");
        }
        event.setDisclosuresShown(DISCLOSURE);
        event.setCustomerImpact("informational");
        event.setService("userFront-erica");
        event.setServiceVersion("0.0.1-SNAPSHOT");
        event.setRetentionClass("RAI_AUDIT_7Y");
        return event;
    }

    public String hashInput(String text) {
        return EricaRedactor.sha256(salt, text);
    }

    public String redact(String text, Collection<String> sensitiveTerms) {
        return EricaRedactor.redact(text, sensitiveTerms);
    }

    /** Financial and account-changing actions: the caller must not proceed if this throws. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publishOrFail(EricaAuditEvent event) {
        try {
            auditEventDao.save(event);
        } catch (RuntimeException e) {
            LOG.error("RAI audit write failed for {} event {}; blocking action", event.getActionType(), event.getEventId());
            throw new EricaAuditUnavailableException("Erica audit sink unavailable", e);
        }
    }

    /** Informational actions: never block the customer, but alert loudly on failure. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publish(EricaAuditEvent event) {
        try {
            auditEventDao.save(event);
        } catch (RuntimeException e) {
            LOG.error("ALERT: RAI audit write failed for {} event {}", event.getActionType(), event.getEventId());
        }
    }
}
