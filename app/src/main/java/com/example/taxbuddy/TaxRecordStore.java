package com.example.taxbuddy;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TaxRecordStore {

    private static final String PREFS = "tax_records";
    private static final String KEY = "list";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static BigDecimal dec(JSONObject o, String name) {
        String raw = o.optString(name, "0");
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static List<TaxRecord> readAll(Context c) {
        List<TaxRecord> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Map<String, BigDecimal> reliefs = new LinkedHashMap<>();
                JSONObject relObj = o.optJSONObject("reliefs");
                if (relObj != null) {
                    Iterator<String> keys = relObj.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        reliefs.put(k, dec(relObj, k));
                    }
                }
                out.add(new TaxRecord(
                        o.getLong("id"),
                        o.optString("year", "YA 2025"),
                        o.optString("label", "YA 2025 Estimate"),
                        o.getLong("saved"),
                        dec(o, "b6"), dec(o, "b7"), dec(o, "b9"), dec(o, "b13"),
                        dec(o, "b14"), dec(o, "b16"), dec(o, "b18"), dec(o, "b19"),
                        dec(o, "b21"), dec(o, "b22"), dec(o, "credits"),
                        dec(o, "b26"), dec(o, "b27"), dec(o, "b28"),
                        reliefs));
            }
        } catch (JSONException e) {
            // ignore damaged data
        }
        return out;
    }

    private static void writeAll(Context c, List<TaxRecord> list) {
        JSONArray arr = new JSONArray();
        try {
            for (TaxRecord r : list) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("year", r.year);
                o.put("label", r.label);
                o.put("saved", r.savedMillis);
                o.put("b6", r.b6.toPlainString());
                o.put("b7", r.b7.toPlainString());
                o.put("b9", r.b9.toPlainString());
                o.put("b13", r.b13.toPlainString());
                o.put("b14", r.b14.toPlainString());
                o.put("b16", r.b16.toPlainString());
                o.put("b18", r.b18.toPlainString());
                o.put("b19", r.b19.toPlainString());
                o.put("b21", r.b21.toPlainString());
                o.put("b22", r.b22.toPlainString());
                o.put("credits", r.credits.toPlainString());
                o.put("b26", r.b26.toPlainString());
                o.put("b27", r.b27.toPlainString());
                o.put("b28", r.b28.toPlainString());

                JSONObject relObj = new JSONObject();
                for (Map.Entry<String, BigDecimal> e : r.reliefs.entrySet()) {
                    relObj.put(e.getKey(), e.getValue().toPlainString());
                }
                o.put("reliefs", relObj);
                arr.put(o);
            }
        } catch (JSONException ex) {
            return;
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply();
    }

    /** All saved tax calculation summaries, newest first. */
    public static List<TaxRecord> listAll(Context c) {
        List<TaxRecord> out = readAll(c);
        Collections.sort(out, (a, b) -> Long.compare(b.savedMillis, a.savedMillis));
        return out;
    }

    /** Add a new record, or replace one with the same id. */
    public static void save(Context c, TaxRecord record) {
        List<TaxRecord> all = readAll(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == record.id) {
                all.set(i, record);
                found = true;
                break;
            }
        }
        if (!found) all.add(record);
        writeAll(c, all);
    }

    public static void delete(Context c, long id) {
        List<TaxRecord> all = readAll(c);
        all.removeIf(r -> r.id == id);
        writeAll(c, all);
    }

    public static void clearAll(Context c) {
        prefs(c).edit().clear().apply();
    }
}
