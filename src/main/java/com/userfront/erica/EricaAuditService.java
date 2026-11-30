package com.userfront.erica;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.userfront.dao.EricaAuditEventDao;
import com.userfront.domain.EricaAuditEvent;

/**
 * Writes Responsible AI audit events for Erica, each in its own committed transaction.
 * TODO(RAI): bind to the bank's sanctioned audit sink; the erica_audit_event table is the interim append-only store.
 */
@Service
public class EricaAuditService {

    public static final String SCHEMA_VERSION = "1.0";
    public static final String DISCLOSURE = "ERICA_VIRTUAL_ASSISTANT_NOT_A_PERSON";

    private static final Logger LOG = LoggerFactory.getLogger(EricaAuditService.class);
    private static final int MAX_INPUT_TEXT = 1000;
    private static final int MAX_OUTPUT_TEXT = 2000;
    private static final AtomicLong LAST_TIMESTAMP = new AtomicLong();

    private final EricaAuditEventDao auditEventDao;
    private final TransactionTemplate auditTransaction;
    private final byte[] hashKey;
    private final String modelInventoryId;

    public EricaAuditService(EricaAuditEventDao auditEventDao,
                             PlatformTransactionManager transactionManager,
                             @Value("${erica.audit.hash-key:}") String hashKey,
                             @Value("${erica.audit.model-inventory-id:TODO-RAI-MRM-INVENTORY-ID}") String modelInventoryId) {
        this.auditEventDao = auditEventDao;
        this.auditTransaction = new TransactionTemplate(transactionManager);
        this.auditTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.modelInventoryId = modelInventoryId;
        if (hashKey == null || hashKey.isEmpty()) {
            LOG.warn("erica.audit.hash-key is not set; using a random per-process key, so audit references are not linkable across restarts");
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.hashKey = random;
        } else {
            this.hashKey = hashKey.getBytes(StandardCharsets.UTF_8);
        }
    }

    public static String newCorrelationId() {
        return UUID.randomUUID().toString();
    }

    public EricaAuditEvent newEvent(String actionType, EricaIntent intent, String correlationId,
                                    String username, String sessionId) {
        EricaAuditEvent event = new EricaAuditEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setSchemaVersion(SCHEMA_VERSION);
        event.setTimestamp(new Date(nextTimestamp()));
        event.setCorrelationId(correlationId);
        event.setCustomerRef(EricaRedactor.hmac(hashKey, "customer:" + username));
        event.setSessionRef(EricaRedactor.hmac(hashKey, "session:" + sessionId));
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
        return EricaRedactor.hmac(hashKey, "input:" + text);
    }

    public String stateKey(String username) {
        return EricaRedactor.hmac(hashKey, "state:" + username).substring(0, 16);
    }

    public String redact(String text, Collection<String> sensitiveTerms) {
        return EricaRedactor.redact(text, sensitiveTerms);
    }

    /** Financial and account-changing actions: the caller must not proceed if this throws. */
    public void publishOrFail(EricaAuditEvent event) {
        try {
            write(event);
        } catch (RuntimeException e) {
            LOG.error("RAI audit write failed for {} event {}; blocking action", event.getActionType(), event.getEventId());
            throw new EricaAuditUnavailableException("Erica audit sink unavailable", e);
        }
    }

    /** Informational actions: never block the customer, but alert loudly on failure. */
    public void publish(EricaAuditEvent event) {
        try {
            write(event);
        } catch (RuntimeException e) {
            LOG.error("ALERT: RAI audit write failed for {} event {}", event.getActionType(), event.getEventId());
        }
    }

    // Strictly increasing per process, so events in one request keep their order.
    private static long nextTimestamp() {
        long now = System.currentTimeMillis();
        return LAST_TIMESTAMP.updateAndGet(last -> Math.max(now, last + 1));
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    // The commit happens inside execute(), so commit-time failures reach the callers' catch blocks.
    private void write(EricaAuditEvent event) {
        event.setInputRedacted(truncate(event.getInputRedacted(), MAX_INPUT_TEXT));
        event.setOutputRedacted(truncate(event.getOutputRedacted(), MAX_OUTPUT_TEXT));
        auditTransaction.execute(status -> auditEventDao.save(event));
    }
}
