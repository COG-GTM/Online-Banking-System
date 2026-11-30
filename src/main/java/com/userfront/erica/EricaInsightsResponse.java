package com.userfront.erica;

import java.util.List;

public class EricaInsightsResponse {

    private final String correlationId;
    private final String greeting;
    private final List<EricaInsight> insights;

    public EricaInsightsResponse(String correlationId, String greeting, List<EricaInsight> insights) {
        this.correlationId = correlationId;
        this.greeting = greeting;
        this.insights = insights;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getGreeting() {
        return greeting;
    }

    public List<EricaInsight> getInsights() {
        return insights;
    }
}
