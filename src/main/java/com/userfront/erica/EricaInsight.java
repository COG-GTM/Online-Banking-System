package com.userfront.erica;

public class EricaInsight {

    private final String intent;
    private final String title;
    private final String detail;

    public EricaInsight(EricaIntent intent, String title, String detail) {
        this.intent = intent.name();
        this.title = title;
        this.detail = detail;
    }

    public String getIntent() {
        return intent;
    }

    public String getTitle() {
        return title;
    }

    public String getDetail() {
        return detail;
    }
}
