package com.userfront.erica;

import java.io.Serializable;

/** A card action Erica staged for this session; it can be confirmed once. */
public class EricaPendingAction implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String type;
    private final String confirmationId;
    private final String correlationId;

    public EricaPendingAction(String type, String confirmationId, String correlationId) {
        this.type = type;
        this.confirmationId = confirmationId;
        this.correlationId = correlationId;
    }

    public String getType() { return type; }
    public String getConfirmationId() { return confirmationId; }
    public String getCorrelationId() { return correlationId; }
}
