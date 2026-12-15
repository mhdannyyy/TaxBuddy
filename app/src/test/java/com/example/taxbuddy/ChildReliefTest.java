package com.example.taxbuddy;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public class ChildReliefTest {
    @Test public void countsDetermineG16AndFlowIntoChargeableIncome() {
        Map<String, BigDecimal> inputs = new HashMap<>();
        inputs.put("b1", new BigDecimal("125600"));
        inputs.put("kidsU18", BigDecimal.ONE);
        inputs.put("kidsHigh", BigDecimal.ONE);
        TaxCalculator.Result result = TaxCalculator.calculate(inputs);
        assertEquals(0, new BigDecimal("10000").compareTo(result.reliefs.get("G16 Children")));
        assertEquals(0, new BigDecimal("106600").compareTo(result.b14));
        inputs.put("kidsHigh", BigDecimal.ZERO);
        inputs.put("kidsU18", new BigDecimal("2000"));
        assertEquals(0, new BigDecimal("4000000").compareTo(
                TaxCalculator.calculate(inputs).reliefs.get("G16 Children")));
    }
}
