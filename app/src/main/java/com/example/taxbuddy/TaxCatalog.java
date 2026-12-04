package com.example.taxbuddy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Single source of truth for sections, items and input fields. */
public class TaxCatalog {

    public static final int AMOUNT = 0, COUNT = 1, CHOICE = 2, TOGGLE = 3, EXPENSE = 4;

    public static class Field {
        public final String key, label;
        public final int type;
        public final long cap;       // for EXPENSE fields: the relief limit (progress bar)
        public final String[] options;

        Field(String key, String label, int type, long cap, String... options) {
            this.key = key;
            this.label = label;
            this.type = type;
            this.cap = cap;
            this.options = options;
        }
    }

    public static class Item {
        public final String id, title, note;
        public final List<Field> fields;

        Item(String id, String title, String note, Field... fields) {
            this.id = id;
            this.title = title;
            this.note = note;
            this.fields = Arrays.asList(fields);
        }
    }

    public static class Section {
        public final String title;
        public final boolean open;
        public final List<Item> items;

        Section(String title, boolean open, Item... items) {
            this.title = title;
            this.open = open;
            this.items = Arrays.asList(items);
        }
    }

    private static List<Section> cache;

    public static List<Section> sections() {
        if (cache == null) cache = build();
        return cache;
    }

    public static Item findItem(String id) {
        if (id == null) return null;
        for (Section s : sections())
            for (Item i : s.items)
                if (i.id.equals(id)) return i;
        return null;
    }

    // ---------- small builders ----------
    private static Field amt(String key, String label) { return new Field(key, label, AMOUNT, 0); }
    private static Field cnt(String key, String label) { return new Field(key, label, COUNT, 0); }
    private static Field tog(String key, String label) { return new Field(key, label, TOGGLE, 0); }
    private static Field choice(String key, String label, String... o) { return new Field(key, label, CHOICE, 0, o); }
    private static Field exp(String key, String label, long cap) { return new Field(key, label, EXPENSE, cap); }
    private static Item item(String id, String title, String note, Field... f) { return new Item(id, title, note, f); }

    private static List<Section> build() {
        List<Section> list = new ArrayList<>();

        list.add(new Section("Personal Information", true,
                item("residency", "Tax residency", "",
                        choice("nonres", "Tax residency for YA 2025", "Malaysian tax resident", "Non-resident")),
                item("marital", "Marital status", "",
                        choice("marital", "Marital status", "Single", "Married", "Divorced", "Widowed")),
                item("assessment", "Assessment type",
                        "Joint assessment needs marital status 'Married'. It gives the RM4,000 spouse relief (G14) and the spouse rebate.",
                        choice("joint", "Assessment type", "Individual / separate assessment", "Joint - spouse has no income")),
                item("dependants", "Dependants",
                        "Enter the number of eligible unmarried children in each group. For one child, enter 1. Disabled-child and 50% shared claims are not supported yet.",
                        cnt("kidsU18", "Children under 18 (G16, RM2,000 each)"),
                        cnt("kidsHigh", "Children 18+ in higher education (G16, RM8,000 each)"))));

        list.add(new Section("Annual Income", false,
                item("b1", "Employment income (B1)", "Use the statutory amount from your EA/EC form.",
                        amt("b1", "Employment income (RM)")),
                item("b2", "Dividend income (B2)",
                        "Enter total Malaysian company dividends. The first RM100,000 is excluded automatically.",
                        amt("b2", "Dividends before exclusion (RM)")),
                item("b3", "Rental income (B3)", "After allowed expenses.", amt("b3", "Rental income (RM)")),
                item("b4", "Other income (B4)", "", amt("b4", "Other taxable income (RM)"))));

        list.add(new Section("Tax Reliefs", false,
                item("g2", "Parents and grandparents (G2)", "Combined limit RM8,000.",
                        exp("g2", "Medical, dental, carer", 8000),
                        exp("g2exam", "Complete medical exam", 1000)),
                item("g5", "Education (G5)", "Combined limit RM7,000.",
                        exp("g5", "Education fees", 7000),
                        exp("g5up", "Upskilling courses", 2000)),
                item("g6", "Medical expenses (G6-G8)", "G6, G7 and G8 together are limited to RM10,000.",
                        exp("g6", "Serious disease / fertility treatment (G6)", 10000),
                        exp("g6vac", "Vaccination (G6)", 1000),
                        exp("g6dent", "Dental (G6)", 1000),
                        exp("g7", "Exams, tests, mental health (G7)", 1000),
                        exp("g8", "Child learning disability (G8)", 6000)),
                item("g9", "Lifestyle (G9)", "Limit RM2,500.", exp("g9", "Lifestyle expenses", 2500)),
                item("g10", "Sports (G10)", "Limit RM1,000.", exp("g10", "Sports expenses", 1000)),
                item("g17", "EPF and insurance (G17, G19)",
                        "G17 is limited to RM7,000 (RM4,000 + RM3,000). G19 is limited to RM4,000.",
                        amt("g17c", "EPF: compulsory / approved scheme (RM)"),
                        amt("g17v", "EPF: voluntary contributions (RM)"),
                        amt("g17l", "Life insurance / family takaful (RM)"),
                        amt("g19", "Education & medical insurance (G19, RM)")),
                item("g20", "SOCSO and EIS (G20)", "Limit RM350.", amt("g20", "SOCSO + EIS paid by you (RM)"))));

        list.add(new Section("Family Tax Reliefs", false,
                item("g14", "Spouse (G14-G15)",
                        "The RM4,000 spouse relief comes from choosing 'Joint - spouse has no income' under Assessment type.",
                        tog("disSpouse", "Spouse is disabled (G15, +RM6,000)"),
                        amt("alimony", "Alimony paid to former wife (G14, RM)")),
                item("g16", "Children (G16)", "Use the same child counts as Dependants. For one child, enter 1. TaxBuddy applies the relief amount automatically.",
                        cnt("kidsU18", "Children under 18 (RM2,000 each)"),
                        cnt("kidsHigh", "Children 18+ in higher education (RM8,000 each)")),
                item("g11", "Breastfeeding equipment (G11)", "Limit RM1,000, once every 2 years.",
                        exp("g11", "Breastfeeding equipment", 1000)),
                item("g12", "Childcare (G12)", "Child aged 6 or below. Limit RM3,000.",
                        exp("g12", "Childcare / kindergarten fees", 3000)),
                item("g13", "SSPN (G13)", "Limit RM8,000 after withdrawals. Tuition-fee withdrawals do not count.",
                        amt("g13dep", "Deposits in 2025 (RM)"),
                        amt("g13wd", "Withdrawals, not for tuition fees (RM)"))));

        list.add(new Section("Donations & Contributions", false,
                item("f1", "Government donations (F1)", "", amt("f1", "Cash gifts to government (RM)")),
                item("f2a", "Approved organisations (F2a)", "F2a-F2d together are limited to 10% of total income.",
                        amt("f2a", "Donations to approved bodies (RM)")),
                item("f2b", "Other special donations (F2b-F7)", "",
                        amt("f2bd", "Sports, national projects, wakaf (F2b-F2d)"),
                        amt("f4", "Libraries (F4, max RM20,000)"),
                        amt("f6", "Approved healthcare facilities (F6, max RM20,000)"),
                        amt("f357", "Artefacts, disabled facilities, galleries (F3, F5, F7)"))));

        list.add(new Section("Rebates & Tax Payments", false,
                item("zakat", "Zakat and fitrah (B21)", "", amt("zakat", "Paid in 2025 (RM)")),
                item("pcb", "PCB / MTD (B27)", "Tax deducted monthly by your employer.",
                        amt("pcb", "Total PCB / MTD (RM)")),
                item("cp500", "CP500 instalments (B27)", "", amt("cp500", "Instalments paid (RM)"))));

        list.add(new Section("Advanced Tax Options", false,
                item("b5", "Foreign income (B5)", "Taxable foreign income received in Malaysia.",
                        amt("b5", "Foreign income (RM)")),
                item("b7", "Investment incentives (B7)", "",
                        choice("invType", "Incentive type", "None", "Angel investor (approved)", "Equity crowdfunding (ECF)"),
                        amt("invAmt", "Eligible investment amount (RM)")),
                item("g18", "Private retirement schemes (G18)", "Limit RM3,000.",
                        amt("g18", "PRS / deferred annuity (RM)")),
                item("g21", "EV charging and composting machine (G21)", "Limit RM2,500.",
                        amt("g21", "Expenses (RM)")),
                item("levy", "Departure levy (B21)", "Actual levy paid for your own Umrah trip.",
                        amt("levy", "Levy paid (RM)")),
                item("credits", "Tax credits (B23, B24)", "",
                        amt("hk6", "Section 110 deduction, HK-6 amount B (RM)"),
                        amt("hk89", "Foreign tax credit allowed, HK-8 / HK-9 (RM)")),
                item("d107", "Section 107D deduction (B27)", "", amt("d107", "Deducted in 2025 (RM)"))));

        return list;
    }
}