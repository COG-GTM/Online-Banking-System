package com.userfront.erica;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class EricaReply {

    private String correlationId;
    private String intent;
    private final List<String> messages = new ArrayList<>();
    private Action action;
    private Link link;
    private final List<String> quickReplies = new ArrayList<>();

    public EricaReply(EricaIntent intent) {
        this.intent = intent.name();
    }

    public EricaReply say(String message) {
        messages.add(message);
        return this;
    }

    public EricaReply chips(String... replies) {
        for (String r : replies) {
            quickReplies.add(r);
        }
        return this;
    }

    public String text() {
        return String.join(" ", messages);
    }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getIntent() { return intent; }
    public List<String> getMessages() { return messages; }
    public Action getAction() { return action; }
    public void setAction(Action action) { this.action = action; }
    public Link getLink() { return link; }
    public void setLink(Link link) { this.link = link; }
    public List<String> getQuickReplies() { return quickReplies; }

    public static class Action {
        private final String type;
        private final String label;
        private final String confirm;
        private final String confirmLabel;
        private String confirmationId;

        public Action(String type, String label, String confirm, String confirmLabel) {
            this.type = type;
            this.label = label;
            this.confirm = confirm;
            this.confirmLabel = confirmLabel;
        }

        public String getType() { return type; }
        public String getLabel() { return label; }
        public String getConfirm() { return confirm; }
        public String getConfirmLabel() { return confirmLabel; }
        public String getConfirmationId() { return confirmationId; }
        public void setConfirmationId(String confirmationId) { this.confirmationId = confirmationId; }
    }

    public static class Link {
        private final String label;
        private final String href;

        public Link(String label, String href) {
            this.label = label;
            this.href = href;
        }

        public String getLabel() { return label; }
        public String getHref() { return href; }
    }
}
