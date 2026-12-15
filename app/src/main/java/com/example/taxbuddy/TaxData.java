package com.example.taxbuddy;

import android.content.Context;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Stores what the user entered (in Firebase) and feeds it to the calculator. */
public class TaxData {

    public static String get(Context c, String key) {
        CloudAccount cloud = ((CloudActivity)c).cloud;
        return cloud.group("inputs").optString(key, "");
    }

    static String get(Context c, TaxCatalog.Field field) {
        if (field.type == TaxCatalog.EXPENSE) {
            BigDecimal total = ExpenseStore.total(c, field.key);
            if (total.signum() != 0) return total.toPlainString();
        }
        return get(c, field.key);
    }

    public static BigDecimal num(String s) {
        if (s == null || s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    static boolean validNumber(String raw, boolean whole) {
        return raw.isEmpty() || raw.matches(whole ? "[0-9]{1,15}" : "[0-9]{1,15}([.][0-9]{1,2})?");
    }

    static boolean applies(Context context,String key){
        CloudAccount account=((CloudActivity)context).cloud;
        if(!account.group("draft").optBoolean("include_"+key,true))return false;
        if(key.equals("joint"))return "1".equals(get(context,"marital"));
        if(key.equals("disSpouse"))return "1".equals(get(context,"marital"))&&"1".equals(get(context,"joint"));
        if(key.equals("invAmt"))return num(get(context,"invType")).signum()>0;
        if(key.equals("homePrice")||key.equals("homeInterest")||key.equals("homeAllInterest"))
            return "1".equals(get(context,"homeEligible"));
        return true;
    }

    /** Every catalog field as a number (blank = 0). */
    public static Map<String, BigDecimal> toInputs(Context c) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (TaxCatalog.Section s : TaxCatalog.sections())
            for (TaxCatalog.Item i : s.items)
                for (TaxCatalog.Field f : i.fields)
                    map.put(f.key, applies(c,f.key)?num(get(c,f)):BigDecimal.ZERO);
        return map;
    }
}