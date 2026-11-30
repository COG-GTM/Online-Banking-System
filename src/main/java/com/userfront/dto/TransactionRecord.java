package com.userfront.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;

import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.SavingsTransaction;

public class TransactionRecord {

    public static final String PRIMARY = "Primary";
    public static final String SAVINGS = "Savings";

    private final Long id;
    private final String account;
    private final Date date;
    private final String description;
    private final String type;
    private final String status;
    private final BigDecimal amount;
    private final BigDecimal availableBalance;

    public TransactionRecord(Long id, String account, Date date, String description, String type, String status,
                             BigDecimal amount, BigDecimal availableBalance) {
        this.id = id;
        this.account = account;
        this.date = date;
        this.description = description;
        this.type = type;
        this.status = status;
        this.amount = amount;
        this.availableBalance = availableBalance;
    }

    public static TransactionRecord of(PrimaryTransaction t) {
        return new TransactionRecord(t.getId(), PRIMARY, t.getDate(), t.getDescription(), t.getType(), t.getStatus(),
                money(t.getAmount()), t.getAvailableBalance());
    }

    public static TransactionRecord of(SavingsTransaction t) {
        return new TransactionRecord(t.getId(), SAVINGS, t.getDate(), t.getDescription(), t.getType(), t.getStatus(),
                money(t.getAmount()), t.getAvailableBalance());
    }

    private static BigDecimal money(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public String getAccount() {
        return account;
    }

    public Date getDate() {
        return date;
    }

    public String getDescription() {
        return description;
    }

    public String getType() {
        return type;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getAvailableBalance() {
        return availableBalance;
    }
}
