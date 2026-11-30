package com.userfront.erica;

import java.util.List;

public class EricaInsightsResponse {

    private final String correlationId;
    private final String stateKey;
    private final String greeting;
    private final List<EricaInsight> insights;

    public EricaInsightsResponse(String correlationId, String stateKey, String greeting, List<EricaInsight> insights) {
        this.correlationId = correlationId;
        this.stateKey = stateKey;
        this.greeting = greeting;
        this.insights = insights;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    /** Opaque per-customer key the widget uses to scope its tab storage. */
    public String getStateKey() {
        return stateKey;
    }

    public String getGreeting() {
        return greeting;
    }

    public List<EricaInsight> getInsights() {
        return insights;
    }
}
