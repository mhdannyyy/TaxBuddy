package com.example.taxbuddy;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import org.json.JSONObject;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.text.InputType;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.appcompat.app.AlertDialog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CalculateActivity extends CloudActivity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Map<TaxCatalog.Item, TextView> summaryViews = new HashMap<>();

    private LinearLayout sections, resultCard, resultContainer;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override protected void showRecords() {
        setContentView(R.layout.activity_calculate);

        View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);

        scroll = findViewById(R.id.scroll);
        sections = findViewById(R.id.sections);
        resultCard = findViewById(R.id.resultCard);
        resultContainer = findViewById(R.id.resultContainer);

        for (TaxCatalog.Section s : TaxCatalog.sections()) buildSection(s);

        findViewById(R.id.btnCalculate).setOnClickListener(v -> calculate());
        findViewById(R.id.tvReset).setOnClickListener(v -> resetAll());
    }

    @Override
    protected void refreshRecords() {
        refreshSummaries();
        resultCard.setVisibility(View.GONE); // inputs may have changed, so hide the old result
    }

    // =====================================================================
    //  SECTIONS AND ROWS
    // =====================================================================

    private void buildSection(TaxCatalog.Section section) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        cardLp.topMargin = dp(12);
        sections.addView(card, cardLp);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(16), dp(16), dp(16));
        header.setClickable(true);
        header.setFocusable(true);
        card.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView title = new TextView(this);
        title.setText(section.title);
        title.setTextColor(color(R.color.tb_text_primary));
        title.setTextSize(15);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_chevron);
        arrow.setRotation(section.open ? 270f : 90f);
        header.addView(arrow, new LinearLayout.LayoutParams(dp(22), dp(22)));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(section.open ? View.VISIBLE : View.GONE);
        card.addView(body, new LinearLayout.LayoutParams(MATCH, WRAP));

        for (TaxCatalog.Item item : section.items) addItemRow(body, item);

        header.setOnClickListener(v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            arrow.animate().rotation(open ? 90f : 270f).setDuration(200).start();
        });
    }

    private void addItemRow(LinearLayout body, TaxCatalog.Item item) {
        View divider = new View(this);
        divider.setBackgroundColor(color(R.color.tb_card_stroke));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(MATCH, dp(1));
        dLp.leftMargin = dp(16);
        dLp.rightMargin = dp(16);
        body.addView(divider, dLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setClickable(true);
        row.setFocusable(true);
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);

        TextView name = new TextView(this);
        name.setText(item.title);
        name.setTextColor(color(R.color.tb_text_primary));
        name.setTextSize(14);
        row.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView summary = new TextView(this);
        summary.setTextColor(color(R.color.tb_text_secondary));
        summary.setTextSize(12);
        summary.setGravity(Gravity.END);
        row.addView(summary, new LinearLayout.LayoutParams(WRAP, WRAP));
        summaryViews.put(item, summary);

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        cLp.leftMargin = dp(6);
        row.addView(chevron, cLp);

        row.setOnClickListener(v -> {
            Intent i = new Intent(this, EntryActivity.class);
            i.putExtra(EntryActivity.EXTRA_ITEM, item.id);
            startActivity(i);
        });

        body.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void refreshSummaries() {
        for (Map.Entry<TaxCatalog.Item, TextView> e : summaryViews.entrySet()) {
            e.getValue().setText(summary(e.getKey()));
        }
    }

    private String summary(TaxCatalog.Item item) {
        // Single choice item: show the chosen option
        if (item.fields.size() == 1 && item.fields.get(0).type == TaxCatalog.CHOICE) {
            TaxCatalog.Field f = item.fields.get(0);
            int idx = TaxData.num(TaxData.get(this, f)).intValue();
            if (idx < 0 || idx >= f.options.length) idx = 0;
            return f.options[idx];
        }

        int entered = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (TaxCatalog.Field f : item.fields) {
            BigDecimal v = TaxData.num(TaxData.get(this, f));
            if (v.signum() != 0) entered++;
            if (f.type == TaxCatalog.AMOUNT || f.type == TaxCatalog.EXPENSE) total = total.add(v);
        }
        if (entered == 0) return "Not set";
        if (item.fields.size() == 1) return money(total);
        return entered + " entered";
    }

    // =====================================================================
    //  CALCULATE
    // =====================================================================

    private void calculate() {
        Map<String, BigDecimal> in = TaxData.toInputs(this);

        boolean married = in.get("marital").intValue() == 1;
        if (!married && in.get("joint").signum() > 0) {
            Toast.makeText(this, "Joint assessment needs marital status 'Married'",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String young = TaxData.get(this, "kidsU18");
        String studying = TaxData.get(this, "kidsHigh");
        boolean valid = young.matches("[0-9]*") && studying.matches("[0-9]*");
        BigDecimal count = in.get("kidsU18").add(in.get("kidsHigh"));
        // A review prompt catches values entered in ringgit without imposing a tax eligibility limit.
        if (!valid || count.compareTo(BigDecimal.valueOf(100)) >= 0) {
            resultCard.setVisibility(View.GONE);
            AlertDialog.Builder review = new AlertDialog.Builder(this)
                    .setTitle("Check the number of children")
                    .setMessage("Under 18: " + (young.isEmpty() ? "0" : young)
                            + "\nQualifying higher education: " + (studying.isEmpty() ? "0" : studying)
                            + "\n\nEnter 1 for one child. TaxBuddy applies the relief rate automatically.")
                    .setPositiveButton("Edit counts", (d, w) -> editChildren())
                    .setNegativeButton("Cancel", null);
            if (valid) review.setNeutralButton("Counts are correct", (d, w) -> showResult(TaxCalculator.calculate(in)));
            review.show();
            return;
        }
        showResult(TaxCalculator.calculate(in));
    }

    private void editChildren() {
        startActivity(new Intent(this, EntryActivity.class).putExtra(EntryActivity.EXTRA_ITEM, "g16"));
    }

    private void showResult(TaxCalculator.Result r) {
        resultContainer.removeAllViews();

        if (r.outsideBe) {
            addText("Outside Form BE", 18, true, R.color.tb_text_primary, 0);
            addText("Form BE is for tax residents. Non-residents are taxed under different rules, "
                    + "so TaxBuddy cannot estimate this return.", 13, false, R.color.tb_text_secondary, 8);
            resultCard.setVisibility(View.VISIBLE);
            scrollToResult();
            return;
        }

        int sign = r.b28.signum();
        String label = sign > 0 ? "Estimated balance payable"
                : sign < 0 ? "Tax paid in excess" : "No balance";
        addText(label, 13, false, R.color.tb_text_secondary, 0);
        addText(money(r.b28.abs()), 30, true, R.color.tb_green, 2);
        if (r.b26.signum() > 0) {
            addText("Tax repayable before payments (B26): " + money(r.b26),
                    12, false, R.color.tb_text_secondary, 4);
        }

        addText("Summary", 14, true, R.color.tb_text_primary, 18);
        row("Total income (B6)", r.b6, false);
        if (r.b7.signum() > 0) row("Approved investment exemption (B7)", r.b7, false);
        row("Donations (B9)", r.b9, false);
        row("Personal relief (B13)", r.b13, false);
        row("Chargeable income (B14)", r.b14, true);
        row("Tax on dividends (B16)", r.b16, false);
        row("Tax on other income (B18)", r.b18, false);
        row("Income tax (B19)", r.b19, true);
        row("Rebates and zakat (B21)", r.b21, false);
        row("Tax charged (B22)", r.b22, false);
        if (r.credits.signum() > 0) row("Tax credits (B23 + B24)", r.credits, false);
        row("Tax already paid (B27)", r.b27, false);

        addText("Relief breakdown", 14, true, R.color.tb_text_primary, 18);
        for (Map.Entry<String, BigDecimal> e : r.reliefs.entrySet()) {
            row(e.getKey(), e.getValue(), false);
            if ("G16 Children".equals(e.getKey())) {
                addText(TaxData.num(TaxData.get(this, "kidsU18")).toPlainString() + " × RM 2,000 (under 18)\n"
                        + TaxData.num(TaxData.get(this, "kidsHigh")).toPlainString()
                        + " × RM 8,000 (qualifying higher education)", 13, false, R.color.tb_text_secondary, 4);
                android.widget.Button edit = new android.widget.Button(this);
                edit.setText("Edit child counts");
                edit.setOnClickListener(v -> editChildren());
                resultContainer.addView(edit);
            }
        }

        TextView btnSaveRecord = new TextView(this);
        btnSaveRecord.setText("SAVE RECORD");
        btnSaveRecord.setTextColor(color(R.color.tb_text_primary));
        btnSaveRecord.setTextSize(14);
        btnSaveRecord.setTypeface(btnSaveRecord.getTypeface(), Typeface.BOLD);
        btnSaveRecord.setGravity(Gravity.CENTER);
        btnSaveRecord.setBackgroundResource(R.drawable.bg_button_green);
        btnSaveRecord.setClickable(true);
        btnSaveRecord.setFocusable(true);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(MATCH, dp(48));
        saveLp.topMargin = dp(20);
        resultContainer.addView(btnSaveRecord, saveLp);

        TextView tvViewHistory = new TextView(this);
        tvViewHistory.setText("View saved records in History");
        tvViewHistory.setTextColor(color(R.color.tb_green));
        tvViewHistory.setTextSize(13);
        tvViewHistory.setGravity(Gravity.CENTER);
        tvViewHistory.setPadding(0, dp(12), 0, dp(4));
        tvViewHistory.setClickable(true);
        tvViewHistory.setFocusable(true);
        resultContainer.addView(tvViewHistory, new LinearLayout.LayoutParams(MATCH, WRAP));

        btnSaveRecord.setOnClickListener(v -> showSaveRecordDialog(r, btnSaveRecord));
        tvViewHistory.setOnClickListener(v -> {
            Intent i = new Intent(this, HistoryActivity.class);
            i.putExtra(HistoryActivity.EXTRA_TAB, HistoryActivity.TAB_RECORDS);
            startActivity(i);
        });

        resultCard.setVisibility(View.VISIBLE);
        scrollToResult();
    }
    private void showSaveRecordDialog(TaxCalculator.Result r, TextView btnSaveRecord) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), 0);

        EditText etLabel = new EditText(this);
        etLabel.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etLabel.setHint("Record name (e.g. YA 2025 Final)");
        etLabel.setHintTextColor(color(R.color.tb_text_secondary));
        etLabel.setTextColor(color(R.color.tb_text_primary));
        etLabel.setTextSize(15);
        etLabel.setSingleLine(true);
        etLabel.setBackgroundResource(R.drawable.bg_field);
        etLabel.setPadding(dp(14), 0, dp(14), 0);
        int nextNum = TaxRecordStore.listAll(this).size() + 1;
        etLabel.setText("YA 2025 Estimate #" + nextNum);
        etLabel.setSelection(etLabel.getText().length());
        box.addView(etLabel, new LinearLayout.LayoutParams(MATCH, dp(48)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Save tax record")
                .setView(box)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();

        final long recordId = CloudAccount.newId();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String label = etLabel.getText().toString().trim();
                if (label.isEmpty()) label = "YA 2025 Estimate";

                long now = System.currentTimeMillis();
                TaxRecord record = TaxRecord.fromResult(recordId, "YA 2025", label, now, r);
                saveCloud(() -> TaxRecordStore.save(record), () -> {

                    btnSaveRecord.setText("SAVED TO HISTORY âœ“");
                    Toast.makeText(this, "Tax summary saved to History", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                });
            });
        });
        dialog.show();
    }


    private void scrollToResult() {
        scroll.post(() -> scroll.smoothScrollTo(0, resultCard.getTop() - dp(12)));
    }

    private void resetAll() {
        saveCloud(() -> new JSONObject().put("records/expenses", JSONObject.NULL)
                .put("receipts", JSONObject.NULL).put("records/inputs", JSONObject.NULL), () -> {
        refreshSummaries();
        resultCard.setVisibility(View.GONE);
        scroll.smoothScrollTo(0, 0);
        Toast.makeText(this, "All entries cleared", Toast.LENGTH_SHORT).show();
        });
    }

    // =====================================================================
    //  RESULT HELPERS
    // =====================================================================

    private void addText(String text, int sp, boolean bold, int colorRes, int topMarginDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color(colorRes));
        if (bold) tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(topMarginDp);
        resultContainer.addView(tv, lp);
    }

    private void row(String label, BigDecimal value, boolean bold) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        rowLp.topMargin = dp(8);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(13);
        l.setTextColor(color(bold ? R.color.tb_text_primary : R.color.tb_text_secondary));
        row.addView(l, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView v = new TextView(this);
        v.setText(money(value));
        v.setTextSize(13);
        v.setTextColor(color(R.color.tb_text_primary));
        if (bold) {
            l.setTypeface(l.getTypeface(), Typeface.BOLD);
            v.setTypeface(v.getTypeface(), Typeface.BOLD);
        }
        row.addView(v, new LinearLayout.LayoutParams(WRAP, WRAP));

        resultContainer.addView(row, rowLp);
    }

    private String money(BigDecimal x) {
        return String.format(Locale.US, "RM %,.2f", x.setScale(2, RoundingMode.HALF_UP));
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
