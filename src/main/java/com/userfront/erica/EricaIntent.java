package com.userfront.erica;

public enum EricaIntent {
    LOCK_CARD,
    UNLOCK_CARD,
    ROUTING_NUMBER,
    PAY_BILL,
    SPEND_PATH,
    SUBSCRIPTIONS,
    BILL_REMINDERS,
    BALANCE,
    HELP,
    PII_BLOCKED,
    FALLBACK;

    public String templateId() {
        return "erica.web." + name().toLowerCase();
    }
}
