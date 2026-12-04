package com.example.taxbuddy;

import java.math.BigDecimal;

public class Expense {
    public final long id;
    public final String fieldKey;   // which relief it belongs to, e.g. "g9"
    public final String name;
    public final BigDecimal amount;
    public final long dateMillis;
    public final String receiptUri; // empty for now; used when receipt/OCR is added

    public Expense(long id, String fieldKey, String name, BigDecimal amount,
                   long dateMillis, String receiptUri) {
        this.id = id;
        this.fieldKey = fieldKey;
        this.name = name;
        this.amount = amount;
        this.dateMillis = dateMillis;
        this.receiptUri = receiptUri;
    }
}