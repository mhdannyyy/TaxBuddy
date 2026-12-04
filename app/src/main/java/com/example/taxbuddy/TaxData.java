package com.example.taxbuddy;

import android.content.Context;
import android.content.SharedPreferences;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Stores what the user entered (on the device) and feeds it to the calculator. */
public class TaxData {

    private static final String PREFS = "tax_inputs";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String get(Context c, String key) {
        return prefs(c).getString(key, "");
    }

    public static void put(Context c, String key, String value) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (value == null || value.isEmpty()) e.remove(key);
        else e.putString(key, value);
        e.apply();
    }

    public static void clearAll(Context c) {
        prefs(c).edit().clear().apply();
    }

    public static BigDecimal num(String s) {
        if (s == null || s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /** Every catalog field as a number (blank = 0). */
    public static Map<String, BigDecimal> toInputs(Context c) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (TaxCatalog.Section s : TaxCatalog.sections())
            for (TaxCatalog.Item i : s.items)
                for (TaxCatalog.Field f : i.fields)
                    map.put(f.key, num(get(c, f.key)));
        return map;
    }
}