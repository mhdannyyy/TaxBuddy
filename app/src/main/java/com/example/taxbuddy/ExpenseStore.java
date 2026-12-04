package com.example.taxbuddy;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.List;

public class ExpenseStore {

    private static final String PREFS = "expense_records";
    private static final String KEY = "list";

    // Expenses must fall inside the basis year for YA 2025
    public static final long YA_START =
            new GregorianCalendar(2025, Calendar.JANUARY, 1).getTimeInMillis();
    public static final long YA_END =
            new GregorianCalendar(2025, Calendar.DECEMBER, 31, 23, 59, 59).getTimeInMillis();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static List<Expense> readAll(Context c) {
        List<Expense> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Expense(o.getLong("id"), o.getString("key"), o.getString("name"),
                        new BigDecimal(o.getString("amount")), o.getLong("date"),
                        o.optString("receipt", "")));
            }
        } catch (JSONException | NumberFormatException e) {
            // ignore damaged data
        }
        return out;
    }

    private static void writeAll(Context c, List<Expense> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Expense e : list) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("key", e.fieldKey);
                o.put("name", e.name);
                o.put("amount", e.amount.toPlainString());
                o.put("date", e.dateMillis);
                o.put("receipt", e.receiptUri);
                arr.put(o);
            }
        } catch (JSONException ex) {
            return;
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply();
    }

    /** All saved expenses across every relief, newest first. */
    public static List<Expense> listAll(Context c) {
        List<Expense> out = readAll(c);
        Collections.sort(out, (a, b) -> {
            int cmp = Long.compare(b.dateMillis, a.dateMillis);
            return cmp != 0 ? cmp : Long.compare(b.id, a.id);
        });
        return out;
    }


    /** Expenses for one relief, newest first. */
    public static List<Expense> list(Context c, String fieldKey) {
        List<Expense> out = new ArrayList<>();
        for (Expense e : readAll(c)) if (e.fieldKey.equals(fieldKey)) out.add(e);
        Collections.sort(out, (a, b) -> Long.compare(b.dateMillis, a.dateMillis));
        return out;
    }

    public static BigDecimal total(Context c, String fieldKey) {
        BigDecimal t = BigDecimal.ZERO;
        for (Expense e : list(c, fieldKey)) t = t.add(e.amount);
        return t;
    }

    /** Add a new expense, or replace one with the same id. */
    /** Add a new expense, or replace one with the same id. */
    public static void save(Context c, Expense expense) {
        List<Expense> all = readAll(c);
        String oldKey = null;
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == expense.id) {
                oldKey = all.get(i).fieldKey;
                all.set(i, expense);
                found = true;
                break;
            }
        }
        if (!found) all.add(expense);
        writeAll(c, all);
        if (oldKey != null && !oldKey.equals(expense.fieldKey)) {
            syncTotal(c, oldKey);
        }
        syncTotal(c, expense.fieldKey);
    }


    public static void delete(Context c, Expense expense) {
        List<Expense> all = readAll(c);
        all.removeIf(e -> e.id == expense.id);
        writeAll(c, all);
        syncTotal(c, expense.fieldKey);
    }

    public static void clearField(Context c, String fieldKey) {
        List<Expense> all = readAll(c);
        all.removeIf(e -> e.fieldKey.equals(fieldKey));
        writeAll(c, all);
        syncTotal(c, fieldKey);
    }

    public static void clearAll(Context c) {
        prefs(c).edit().clear().apply();
    }

    /** The calculator reads this total through TaxData, so it needs no changes. */
    private static void syncTotal(Context c, String fieldKey) {
        BigDecimal t = total(c, fieldKey);
        TaxData.put(c, fieldKey, t.signum() == 0 ? "" : t.toPlainString());
    }
}