package com.example.taxbuddy;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Saved snapshot of a full Form BE tax calculation summary. */
public class TaxRecord {
    public final long id;
    public final String year;
    public final String label;
    public final long savedMillis;

    public final BigDecimal b6;       // Total income
    public final BigDecimal b7;       // Approved investment exemption
    public final BigDecimal b9;       // Donations
    public final BigDecimal b13;      // Personal relief
    public final BigDecimal b14;      // Chargeable income
    public final BigDecimal b16;      // Tax on dividends
    public final BigDecimal b18;      // Tax on other income
    public final BigDecimal b19;      // Income tax
    public final BigDecimal b21;      // Rebates and zakat
    public final BigDecimal b22;      // Tax charged
    public final BigDecimal credits;  // Tax credits (B23 + B24)
    public final BigDecimal b26;      // Tax repayable before payments
    public final BigDecimal b27;      // Tax already paid (PCB / CP500 / 107D)
    public final BigDecimal b28;      // Estimated balance payable (+) or excess (-)
    public final Map<String, BigDecimal> reliefs;

    public TaxRecord(long id, String year, String label, long savedMillis,
                     BigDecimal b6, BigDecimal b7, BigDecimal b9, BigDecimal b13,
                     BigDecimal b14, BigDecimal b16, BigDecimal b18, BigDecimal b19,
                     BigDecimal b21, BigDecimal b22, BigDecimal credits,
                     BigDecimal b26, BigDecimal b27, BigDecimal b28,
                     Map<String, BigDecimal> reliefs) {
        this.id = id;
        this.year = year;
        this.label = label;
        this.savedMillis = savedMillis;
        this.b6 = b6;
        this.b7 = b7;
        this.b9 = b9;
        this.b13 = b13;
        this.b14 = b14;
        this.b16 = b16;
        this.b18 = b18;
        this.b19 = b19;
        this.b21 = b21;
        this.b22 = b22;
        this.credits = credits;
        this.b26 = b26;
        this.b27 = b27;
        this.b28 = b28;
        this.reliefs = reliefs == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(reliefs));
    }

    public static TaxRecord fromResult(long id, String year, String label,
                                       long savedMillis, TaxCalculator.Result r) {
        return new TaxRecord(id, year, label, savedMillis,
                r.b6, r.b7, r.b9, r.b13, r.b14, r.b16, r.b18, r.b19,
                r.b21, r.b22, r.credits, r.b26, r.b27, r.b28, r.reliefs);
    }

    public TaxRecord withLabel(String newLabel) {
        return new TaxRecord(id, year, newLabel, savedMillis,
                b6, b7, b9, b13, b14, b16, b18, b19,
                b21, b22, credits, b26, b27, b28, reliefs);
    }
}
