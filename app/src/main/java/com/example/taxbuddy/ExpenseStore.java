package com.example.taxbuddy;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.List;

public class ExpenseStore {


    // Expenses must fall inside the basis year for YA 2025
    public static final long YA_START =
            new GregorianCalendar(2025, Calendar.JANUARY, 1).getTimeInMillis();
    public static final long YA_END =
            new GregorianCalendar(2025, Calendar.DECEMBER, 31, 23, 59, 59).getTimeInMillis();


    private static List<Expense> readAll(Context c) {
        List<Expense> out = new ArrayList<>();
        try {
            JSONObject rows = ((CloudActivity)c).cloud.group("expenses");
            java.util.Iterator<String> keys = rows.keys();
            while (keys.hasNext()) {
                JSONObject o = rows.getJSONObject(keys.next());
                out.add(new Expense(o.getLong("id"), o.getString("key"), o.getString("name"),
                        new BigDecimal(o.getString("amount")), o.getLong("date"),
                        o.optString("receipt").startsWith("cloud/") ? o.optString("receipt") : ""));
            }
        } catch (JSONException | NumberFormatException e) {
            // ignore damaged data
        }
        return out;
    }

    private static JSONObject encode(Expense e) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", e.id);
        o.put("key", e.fieldKey);
        o.put("name", e.name);
        o.put("amount", e.amount.toPlainString());
        o.put("date", e.dateMillis);
        o.put("receipt", e.receiptUri);
        return o;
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
        return ((CloudActivity)c).cloud.total(fieldKey);
    }

    static JSONObject save(Context context, Expense expense) throws Exception {
        JSONObject patch = new JSONObject();
        JSONObject row = encode(expense);
        CloudAccount.attach(ReceiptHelper.receiptsDir(context), row, patch);
        patch.put("records/expenses/r" + expense.id, row);
        patch.put("records/inputs/" + expense.fieldKey, JSONObject.NULL);
        return patch;
    }

    static void remove(JSONObject patch, Expense expense) throws JSONException {
        patch.put("records/expenses/r" + expense.id, JSONObject.NULL);
        patch.put("records/inputs/" + expense.fieldKey, JSONObject.NULL);
        patch.put("receipts/r" + expense.id, JSONObject.NULL);
    }
}
