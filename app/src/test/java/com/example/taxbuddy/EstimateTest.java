package com.example.taxbuddy;

import org.junit.Test;
import static org.junit.Assert.*;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public final class EstimateTest {
    private TaxCalculator.Result estimate(String... pairs){
        Map<String,BigDecimal> inputs=new HashMap<>();
        for(int i=0;i<pairs.length;i+=2) inputs.put(pairs[i],new BigDecimal(pairs[i+1]));
        return TaxCalculator.calculate(inputs);
    }
    private void amount(String expected, BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual));}
    @Test public void draftAndReviewUseTheSameNumberFormat(){
        for(String valid:new String[]{"","0","0.00","125.50","123456789012345.99"})
            assertTrue(valid,TaxData.validNumber(valid,false));
        for(String invalid:new String[]{"-1","1e3","1.001","1,000","1234567890123456","bad"})
            assertFalse(invalid,TaxData.validNumber(invalid,false));
        assertFalse(TaxData.validNumber("1.5",true));
        assertTrue(TaxData.validNumber("2",true));
    }
    @Test public void publishedBandExample(){amount("1230",estimate("b1","54500").b28);}
    @Test public void dividendsAreAllocatedOnce(){amount("4440",estimate("b1","80000","b2","120000","g9","1000").b28);}
    @Test public void ordinarySalaryAndPayments(){amount("200",estimate("b1","90000","f1","1000","g9","1650","g17c","4000","g17l","2500","g19","1500","g20","350","zakat","200","pcb","3300").b28);}
    @Test public void staleSpouseAnswerIsExcluded(){amount("9000",estimate("marital","0","joint","1","disSpouse","1").b13);}
    @Test public void publishedEpfAllocation(){amount("16000",estimate("g17v","6000","g17l","1800").b13);}
    @Test public void sharedMedicalLimit(){amount("19000",estimate("g6","9000","g7","2000","g8","5000").b13);}
    @Test public void sharedHomeLimit(){amount("13200",estimate("homeEligible","1","homePrice","500000","homeInterest","6000","homeAllInterest","10000").b13);}
    @Test(expected=IllegalArgumentException.class) public void incompleteHomeWorksheet(){estimate("homeEligible","1","homeInterest","6000");}
    @Test public void exemptDividendThreshold(){amount("0",estimate("b2","100000").b16);}
    @Test public void excludedHomeClaim(){amount("9000",estimate("homeInterest","6000").b13);}
}
