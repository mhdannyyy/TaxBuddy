package com.example.taxbuddy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/** YA 2025 resident individual (Form BE) tax estimate. Field codes follow the LHDN form. */
public class TaxCalculator {

    public static class Result {
        public boolean outsideBe;
        public BigDecimal b6, b7, b9, b13, b14, b16, b18, b19, b21, b22;
        public BigDecimal credits, b26, b27, b28; // b28 = payable(+) / paid in excess(-)
        public final Map<String, BigDecimal> reliefs = new LinkedHashMap<>();
    }

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // Ten resident tax bands
    private static final long[] LOWER = {0, 5000, 20000, 35000, 50000, 70000, 100000, 400000, 600000, 2000000};
    private static final long[] UPPER = {5000, 20000, 35000, 50000, 70000, 100000, 400000, 600000, 2000000, Long.MAX_VALUE};
    private static final long[] BASE = {0, 0, 150, 600, 1500, 3700, 9400, 84400, 136400, 528400};
    private static final String[] RATE = {"0", "0.01", "0.03", "0.06", "0.11", "0.19", "0.25", "0.26", "0.28", "0.30"};

    private final Map<String, BigDecimal> in;

    private TaxCalculator(Map<String, BigDecimal> in) {
        this.in = in;
    }

    public static Result calculate(Map<String, BigDecimal> in) {
        return new TaxCalculator(in).run();
    }

    // ---------- helpers ----------
    private BigDecimal v(String key) {
        BigDecimal x = in.get(key);
        return x == null ? ZERO : x.max(ZERO);
    }

    private static BigDecimal n(long x) {
        return BigDecimal.valueOf(x);
    }

    private static BigDecimal cap(BigDecimal a, long limit) {
        return a.min(n(limit));
    }

    private static void line(Result r, String label, BigDecimal val) {
        if (val.signum() > 0) r.reliefs.put(label, val);
    }

    public static BigDecimal bandTax(BigDecimal income) {
        int i = 0;
        while (i < UPPER.length - 1 && income.compareTo(n(UPPER[i])) > 0) i++;
        return n(BASE[i]).add(income.subtract(n(LOWER[i])).multiply(new BigDecimal(RATE[i])));
    }

    // ---------- main calculation ----------
    private Result run() {
        Result r = new Result();
        if (v("nonres").signum() > 0) {
            r.outsideBe = true;
            return r;
        }
        boolean joint = v("marital").compareTo(BigDecimal.ONE)==0 && v("joint").compareTo(BigDecimal.ONE)==0; // joint assessment, spouse has no income

        // Stage 1: chargeable income (B1-B14)
        BigDecimal b2 = v("b2").subtract(n(100000)).max(ZERO); // RM100,000 dividend exclusion
        BigDecimal b6 = v("b1").add(b2).add(v("b3")).add(v("b4")).add(v("b5"));

        BigDecimal b7 = ZERO;
        int inv = v("invType").intValue();
        if (inv == 1) { // angel investor
            b7 = v("invAmt").min(b6).min(n(500000));
        } else if (inv == 2) { // equity crowdfunding
            b7 = v("invAmt").multiply(new BigDecimal("0.5")).min(n(50000))
                    .min(b6.multiply(new BigDecimal("0.1")));
        }
        BigDecimal b8 = b6.subtract(b7).max(ZERO);

        // Part F donations (F2a-F2d share a 10% of B6 limit)
        BigDecimal f2 = v("f2a").add(v("f2bd")).min(b6.multiply(new BigDecimal("0.10")));
        BigDecimal f8 = v("f1").add(f2).add(v("f357"))
                .add(cap(v("f4"), 20000)).add(cap(v("f6"), 20000));
        BigDecimal b10 = b8.subtract(f8).max(ZERO);

        // Part G reliefs
        BigDecimal g1 = n(9000);
        BigDecimal g2 = cap(v("g2").add(cap(v("g2exam"), 1000)), 8000);
        BigDecimal g5 = cap(v("g5").add(cap(v("g5up"), 2000)), 7000);

        BigDecimal g6 = v("g6").add(cap(v("g6vac"), 1000)).add(cap(v("g6dent"), 1000));
        BigDecimal g7 = cap(v("g7"), 1000);
        BigDecimal g8 = cap(v("g8"), 6000);
        BigDecimal medical = cap(g6.add(g7).add(g8), 10000); // shared RM10,000

        BigDecimal g9 = cap(v("g9"), 2500);
        BigDecimal g10 = cap(v("g10"), 1000);
        BigDecimal g11 = cap(v("g11"), 1000);
        BigDecimal g12 = cap(v("g12"), 3000);
        BigDecimal g13 = cap(v("g13dep").subtract(v("g13wd")).max(ZERO), 8000);

        BigDecimal spouseBasis = joint ? n(4000) : ZERO;
        BigDecimal g14 = cap(spouseBasis.add(v("alimony")), 4000);
        BigDecimal g15 = (joint && v("disSpouse").signum() > 0) ? n(6000) : ZERO;
        BigDecimal g16 = n(2000).multiply(v("kidsU18")).add(n(8000).multiply(v("kidsHigh")));

        // G17: voluntary EPF is shared between the two categories
        BigDecimal c = v("g17c"), vol = v("g17v"), life = v("g17l");
        BigDecimal volIn4000 = vol.min(n(4000).subtract(c).max(ZERO));
        BigDecimal g17ii = cap(c.add(volIn4000), 4000);
        BigDecimal g17i = cap(life.add(vol).subtract(volIn4000), 3000);
        BigDecimal g17 = g17i.add(g17ii);

        BigDecimal g18 = cap(v("g18"), 3000);
        BigDecimal g19 = cap(v("g19"), 4000);
        BigDecimal g20 = cap(v("g20"), 350);
        BigDecimal g21 = cap(v("g21"), 2500);

        line(r, "G1 Individual", g1);
        line(r, "G2 Parents / grandparents", g2);
        line(r, "G3 Supporting equipment", cap(v("g3"),6000));
        line(r, "G4 Disabled individual", v("g4").signum()>0?n(7000):ZERO);
        line(r, "G5 Education", g5);
        line(r, "G6-G8 Medical", medical);
        line(r, "G9 Lifestyle", g9);
        line(r, "G10 Sports", g10);
        line(r, "G11 Breastfeeding equipment", g11);
        line(r, "G12 Childcare", g12);
        line(r, "G13 SSPN", g13);
        line(r, "G14 Spouse / alimony", g14);
        line(r, "G15 Disabled spouse", g15);
        line(r, "G16 Children", g16);
        line(r, "G17 EPF & life insurance", g17);
        line(r, "G18 PRS / annuity", g18);
        line(r, "G19 Education/medical insurance", g19);
        line(r, "G20 SOCSO & EIS", g20);
        line(r, "G21 EV charging / composting", g21);

        if(v("homeEligible").signum()>0){
            BigDecimal price=v("homePrice"), own=v("homeInterest"), all=v("homeAllInterest");
            if(price.signum()<=0 || all.signum()<=0 || all.compareTo(own)<0)
                throw new IllegalArgumentException("Complete G22 with the property price and valid total eligible interest including your share.");
            long ceiling=price.compareTo(n(500000))<=0?7000:price.compareTo(n(750000))<=0?5000:0;
            BigDecimal allowed=all.compareTo(n(ceiling))<=0?own:n(ceiling).multiply(own).divide(all,java.math.MathContext.DECIMAL128);
            line(r,"G22 First home interest",allowed);
        }
        BigDecimal g23 = ZERO;
        for (BigDecimal val : r.reliefs.values()) g23 = g23.add(val);
        BigDecimal b14 = b10.subtract(g23).max(ZERO);

        // Stage 2: tax (dividend portion at 2%, rest on the bands)
        BigDecimal b15 = b6.signum() > 0
                ? b2.multiply(b14).divide(b6, 10, RoundingMode.HALF_UP) : ZERO;
        BigDecimal b16 = b15.multiply(new BigDecimal("0.02"));
        BigDecimal b17 = b14.subtract(b15);
        BigDecimal b18 = bandTax(b17);
        BigDecimal b19 = b16.add(b18);

        // Stage 3: rebates, credits, payments
        boolean lowIncome = b14.compareTo(n(35000)) <= 0;
        BigDecimal selfRebate = lowIncome ? n(400) : ZERO;
        BigDecimal spouseRebate = (lowIncome && joint) ? n(400) : ZERO;
        BigDecimal b21 = selfRebate.add(spouseRebate).add(v("levy")).add(v("zakat"));
        BigDecimal b22 = b19.subtract(b21).max(ZERO);

        BigDecimal b23 = v("hk6");
        BigDecimal b24 = b22.min(v("hk89"));
        BigDecimal net = b22.subtract(b23).subtract(b24);
        BigDecimal b25 = net.max(ZERO);
        BigDecimal b26 = net.negate().max(ZERO);
        BigDecimal b27 = v("pcb").add(v("d107")).add(v("cp500"));

        r.b6 = b6;
        r.b7 = b7;
        r.b9 = f8;
        r.b13 = g23;
        r.b14 = b14;
        r.b16 = b16;
        r.b18 = b18;
        r.b19 = b19;
        r.b21 = b21;
        r.b22 = b22;
        r.credits = b23.add(b24);
        r.b26 = b26;
        r.b27 = b27;
        r.b28 = b25.subtract(b27);
        return r;
    }
}