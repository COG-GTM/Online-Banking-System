package com.userfront.domain;

import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * Append-only Responsible AI audit record for one Erica action. Holds no raw PII:
 * the customer is a salted hash and text fields are redacted before they get here.
 */
@Entity
@Table(name = "erica_audit_event")
public class EricaAuditEvent {

    @Id
    private String eventId;
    private String schemaVersion;
    private Date timestamp;
    private String correlationId;
    private String parentEventId;
    private String sessionRef;
    private String customerRef;
    private String channel;
    private String locale;
    private String actionType;
    private String intent;
    private String modelInventoryId;
    private String modelName;
    private String modelVersion;
    private String promptTemplateId;
    private String promptTemplateVersion;
    private String inputHash;
    @Column(length = 1000)
    private String inputRedacted;
    @Column(length = 2000)
    private String outputRedacted;
    private String outcome;
    private String rationaleCodes;
    private String guardrails;
    private String disclosuresShown;
    private String customerImpact;
    private boolean humanOversightRequired;
    private long latencyMs;
    private String error;
    private String service;
    private String serviceVersion;
    private String retentionClass;

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(String schemaVersion) { this.schemaVersion = schemaVersion; }
    public Date getTimestamp() { return timestamp; }
    public void setTimestamp(Date timestamp) { this.timestamp = timestamp; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getParentEventId() { return parentEventId; }
    public void setParentEventId(String parentEventId) { this.parentEventId = parentEventId; }
    public String getSessionRef() { return sessionRef; }
    public void setSessionRef(String sessionRef) { this.sessionRef = sessionRef; }
    public String getCustomerRef() { return customerRef; }
    public void setCustomerRef(String customerRef) { this.customerRef = customerRef; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getIntent() { return intent; }
    public void setIntent(String intent) { this.intent = intent; }
    public String getModelInventoryId() { return modelInventoryId; }
    public void setModelInventoryId(String modelInventoryId) { this.modelInventoryId = modelInventoryId; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getPromptTemplateId() { return promptTemplateId; }
    public void setPromptTemplateId(String promptTemplateId) { this.promptTemplateId = promptTemplateId; }
    public String getPromptTemplateVersion() { return promptTemplateVersion; }
    public void setPromptTemplateVersion(String promptTemplateVersion) { this.promptTemplateVersion = promptTemplateVersion; }
    public String getInputHash() { return inputHash; }
    public void setInputHash(String inputHash) { this.inputHash = inputHash; }
    public String getInputRedacted() { return inputRedacted; }
    public void setInputRedacted(String inputRedacted) { this.inputRedacted = inputRedacted; }
    public String getOutputRedacted() { return outputRedacted; }
    public void setOutputRedacted(String outputRedacted) { this.outputRedacted = outputRedacted; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getRationaleCodes() { return rationaleCodes; }
    public void setRationaleCodes(String rationaleCodes) { this.rationaleCodes = rationaleCodes; }
    public String getGuardrails() { return guardrails; }
    public void setGuardrails(String guardrails) { this.guardrails = guardrails; }
    public String getDisclosuresShown() { return disclosuresShown; }
    public void setDisclosuresShown(String disclosuresShown) { this.disclosuresShown = disclosuresShown; }
    public String getCustomerImpact() { return customerImpact; }
    public void setCustomerImpact(String customerImpact) { this.customerImpact = customerImpact; }
    public boolean isHumanOversightRequired() { return humanOversightRequired; }
    public void setHumanOversightRequired(boolean humanOversightRequired) { this.humanOversightRequired = humanOversightRequired; }
    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    public String getService() { return service; }
    public void setService(String service) { this.service = service; }
    public String getServiceVersion() { return serviceVersion; }
    public void setServiceVersion(String serviceVersion) { this.serviceVersion = serviceVersion; }
    public String getRetentionClass() { return retentionClass; }
    public void setRetentionClass(String retentionClass) { this.retentionClass = retentionClass; }
}
