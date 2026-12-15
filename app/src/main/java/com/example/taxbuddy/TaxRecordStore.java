package com.example.taxbuddy;

import android.content.Context;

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
            JSONObject rows = ((CloudActivity)c).cloud.group("history");
            java.util.Iterator<String> keys = rows.keys();
            while (keys.hasNext()) {
                JSONObject o = rows.getJSONObject(keys.next());
                Map<String, BigDecimal> reliefs = new LinkedHashMap<>();
                JSONObject relObj = o.optJSONObject("reliefs");
                if (relObj != null) {
                    Iterator<String> fields = relObj.keys();
                    while (fields.hasNext()) {
                        String k = fields.next();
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

    private static JSONObject encode(TaxRecord r) throws JSONException {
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
        return o;
    }

    /** All saved tax calculation summaries, newest first. */
    public static List<TaxRecord> listAll(Context c) {
        List<TaxRecord> out = readAll(c);
        Collections.sort(out, (a, b) -> Long.compare(b.savedMillis, a.savedMillis));
        return out;
    }

    static JSONObject save(TaxRecord record) throws JSONException {
        return new JSONObject().put("records/history/r" + record.id, encode(record));
    }
}
