package com.example.taxbuddy;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import org.json.JSONObject;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HistoryActivity extends CloudActivity {

    public static final String EXTRA_TAB = "tab";
    public static final int TAB_EXPENSES = 0;
    public static final int TAB_RECORDS = 1;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final String FILTER_ALL = "All";

    // Matches the exact sectors used in HomeActivity's donut chart
    private static final String[] SECTOR_NAMES = {
            "Lifestyle", "Sports", "Medical", "Education", "Parents", "Family"};
    private static final String[][] SECTOR_KEYS = {
            {"g9"},
            {"g10"},
            {"g6", "g6vac", "g6dent", "g7", "g8"},
            {"g5", "g5up"},
            {"g2", "g2exam"},
            {"g11", "g12"}};
    private static final int[] SECTOR_COLORS = {
            R.color.chart_shopping, R.color.chart_technology, R.color.chart_medical,
            R.color.chart_education, R.color.chart_parents, R.color.chart_family};

    private static final String[] MONTH_LABELS = {
            "All 2025", "January 2025", "February 2025", "March 2025",
            "April 2025", "May 2025", "June 2025", "July 2025",
            "August 2025", "September 2025", "October 2025", "November 2025", "December 2025"};

    private static final int SORT_NEWEST = 0;
    private static final int SORT_OLDEST = 1;
    private static final int SORT_HIGHEST = 2;

    private static class ReliefOption {
        final String key;
        final String label;
        final String sector;

        ReliefOption(String key, String label, String sector) {
            this.key = key;
            this.label = label;
            this.sector = sector;
        }
    }

    private final List<ReliefOption> reliefOptions = new ArrayList<>();
    private final Map<String, ReliefOption> reliefByKey = new LinkedHashMap<>();
    private final Map<String, TextView> chipViews = new LinkedHashMap<>();
    private ReceiptPicker receiptPicker;


    private EditText etSearch;
    private TextView btnTopAction, tabExpenses, tabRecords;
    private TextView btnClearSearch, tvMonthFilter, btnSort;
    private TextView tvFooterLabel, tvFooterAmount, tvRecordCount, tvEmptyTitle, tvEmptySub;
    private View chipScroll, btnMonthFilter;
    private LinearLayout chipContainer, itemList, emptyState;

    private int activeTab = TAB_EXPENSES;
    private String selectedSector = FILTER_ALL;
    private int selectedMonth = -1; // -1 = all months, 0..11 = Jan..Dec
    private int sortMode = SORT_NEWEST;
    private String searchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        receiptPicker = new ReceiptPicker(this);
    }

    @Override protected void showRecords() {
        setContentView(R.layout.activity_history);
        Shell.attach(this,1);

        View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        controller.setAppearanceLightStatusBars(Shell.light(this));
        controller.setAppearanceLightNavigationBars(Shell.light(this));

        buildReliefIndex();

        btnTopAction = findViewById(R.id.btnTopAction);
        tabExpenses = findViewById(R.id.tabExpenses);
        tabRecords = findViewById(R.id.tabRecords);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        chipScroll = findViewById(R.id.chipScroll);
        chipContainer = findViewById(R.id.chipContainer);
        btnMonthFilter = findViewById(R.id.btnMonthFilter);
        tvMonthFilter = findViewById(R.id.tvMonthFilter);
        btnSort = findViewById(R.id.btnSort);
        itemList = findViewById(R.id.itemList);
        emptyState = findViewById(R.id.emptyState);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptySub = findViewById(R.id.tvEmptySub);
        tvFooterLabel = findViewById(R.id.tvFooterLabel);
        tvFooterAmount = findViewById(R.id.tvFooterAmount);
        tvRecordCount = findViewById(R.id.tvRecordCount);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnTopAction.setOnClickListener(v -> {
            if (activeTab == TAB_EXPENSES) {
                showExpenseDialog(null);
            } else {
                startActivity(new Intent(this, CalculateActivity.class));
            }
        });
        tabExpenses.setOnClickListener(v -> selectTab(TAB_EXPENSES));
        tabRecords.setOnClickListener(v -> selectTab(TAB_RECORDS));
        btnMonthFilter.setOnClickListener(v -> showMonthPicker());
        btnSort.setOnClickListener(v -> cycleSortMode());

        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ENGLISH);
                btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                refreshList();
            }
        });

        buildChips();
        int initialTab = getIntent().getIntExtra(EXTRA_TAB, TAB_EXPENSES);
        selectTab(initialTab == TAB_RECORDS ? TAB_RECORDS : TAB_EXPENSES);
    }

    @Override
    protected void refreshRecords() {
        refreshList();
        long requested=getIntent().getLongExtra("recordId",0);
        if(requested!=0){
            getIntent().removeExtra("recordId");
            for(TaxRecord record:TaxRecordStore.listAll(this))if(record.id==requested){showTaxRecordDetailDialog(record);return;}
            new AlertDialog.Builder(this).setMessage("This calculation has been deleted.").setPositiveButton("OK",null).show();
        }
    }

    // =====================================================================
    //  TABS
    // =====================================================================

    private void selectTab(int tab) {
        activeTab = tab;
        boolean isExpenses = (tab == TAB_EXPENSES);

        tabExpenses.setBackgroundResource(isExpenses ? R.drawable.bg_chip_selected : 0);
        tabExpenses.setTextColor(color(isExpenses ? R.color.tb_green : R.color.tb_text_secondary));
        tabExpenses.setTypeface(null, isExpenses ? Typeface.BOLD : Typeface.NORMAL);
        if (!isExpenses) tabExpenses.setBackgroundColor(Color.TRANSPARENT);

        tabRecords.setBackgroundResource(!isExpenses ? R.drawable.bg_chip_selected : 0);
        tabRecords.setTextColor(color(!isExpenses ? R.color.tb_green : R.color.tb_text_secondary));
        tabRecords.setTypeface(null, !isExpenses ? Typeface.BOLD : Typeface.NORMAL);
        if (isExpenses) tabRecords.setBackgroundColor(Color.TRANSPARENT);

        btnTopAction.setText(isExpenses ? "+ Add" : "+ Calculate");
        etSearch.setHint(isExpenses ? "Search expenses" : "Search tax records");
        chipScroll.setVisibility(isExpenses ? View.VISIBLE : View.GONE);
        btnMonthFilter.setVisibility(isExpenses ? View.VISIBLE : View.GONE);

        refreshList();
    }

    // =====================================================================
    //  CATALOG & SECTOR MAPPING
    // =====================================================================

    private void buildReliefIndex() {
        for (TaxCatalog.Section section : TaxCatalog.sections()) {
            for (TaxCatalog.Item item : section.items) {
                for (TaxCatalog.Field f : item.fields) {
                    if (f.type == TaxCatalog.EXPENSE) {
                        ReliefOption opt = new ReliefOption(f.key, f.label, sectorForKey(f.key));
                        reliefOptions.add(opt);
                        reliefByKey.put(f.key, opt);
                    }
                }
            }
        }
    }

    private String sectorForKey(String fieldKey) {
        for (int i = 0; i < SECTOR_KEYS.length; i++) {
            for (String k : SECTOR_KEYS[i]) {
                if (k.equals(fieldKey)) return SECTOR_NAMES[i];
            }
        }
        return "Other";
    }

    private int sectorColorRes(String sector) {
        for (int i = 0; i < SECTOR_NAMES.length; i++) {
            if (SECTOR_NAMES[i].equals(sector)) return SECTOR_COLORS[i];
        }
        return R.color.tb_green;
    }

    private String reliefLabel(String fieldKey) {
        ReliefOption opt = reliefByKey.get(fieldKey);
        return opt != null ? opt.label : fieldKey;
    }

    // =====================================================================
    //  CHIPS, MONTH FILTER & SORT
    // =====================================================================

    private void buildChips() {
        chipContainer.removeAllViews();
        chipViews.clear();

        List<String> labels = new ArrayList<>();
        labels.add(FILTER_ALL);
        Collections.addAll(labels, SECTOR_NAMES);

        for (int i = 0; i < labels.size(); i++) {
            String label = labels.get(i);
            TextView chip = new TextView(this);
            chip.setText(label);
            chip.setTextSize(13);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), dp(8), dp(16), dp(8));
            chip.setClickable(true);
            chip.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) lp.leftMargin = dp(8);
            chipContainer.addView(chip, lp);
            chipViews.put(label, chip);

            chip.setOnClickListener(v -> {
                selectedSector = label;
                updateChipStyles();
                refreshList();
            });
        }
        updateChipStyles();
    }

    private void updateChipStyles() {
        for (Map.Entry<String, TextView> entry : chipViews.entrySet()) {
            boolean active = entry.getKey().equals(selectedSector);
            TextView chip = entry.getValue();
            chip.setBackgroundResource(active
                    ? R.drawable.bg_chip_selected
                    : R.drawable.bg_chip_unselected);
            chip.setTextColor(color(active ? R.color.tb_green : R.color.tb_text_primary));
            chip.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void showMonthPicker() {
        int checked = selectedMonth + 1;
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Filter by month")
                .setSingleChoiceItems(MONTH_LABELS, checked, (dialog, which) -> {
                    selectedMonth = which - 1;
                    tvMonthFilter.setText(MONTH_LABELS[which]);
                    refreshList();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .create();
        styleDialog(d);
        d.show();
    }

    private void cycleSortMode() {
        sortMode = (sortMode + 1) % 3;
        if (sortMode == SORT_NEWEST) btnSort.setText("Sort: Newest");
        else if (sortMode == SORT_OLDEST) btnSort.setText("Sort: Oldest");
        else btnSort.setText("Sort: Highest");
        refreshList();
    }

    // =====================================================================
    //  LIST RENDERING
    // =====================================================================

    private void refreshList() {
        if (activeTab == TAB_EXPENSES) {
            refreshExpenses();
        } else {
            refreshTaxRecords();
        }
    }

    private void refreshExpenses() {
        List<Expense> all = ExpenseStore.listAll(this);
        List<Expense> filtered = new ArrayList<>();
        Calendar cal = Calendar.getInstance();

        for (Expense e : all) {
            String sector = sectorForKey(e.fieldKey);
            if (!FILTER_ALL.equals(selectedSector) && !selectedSector.equals(sector)) {
                continue;
            }
            if (selectedMonth >= 0) {
                cal.setTimeInMillis(e.dateMillis);
                if (cal.get(Calendar.MONTH) != selectedMonth) continue;
            }
            if (!searchQuery.isEmpty()) {
                String haystack = (e.name + " " + sector + " "
                        + reliefLabel(e.fieldKey) + " " + formatDate(e.dateMillis))
                        .toLowerCase(Locale.ENGLISH);
                if (!haystack.contains(searchQuery)) continue;
            }
            filtered.add(e);
        }

        if (sortMode == SORT_OLDEST) {
            Collections.sort(filtered, (a, b) -> Long.compare(a.dateMillis, b.dateMillis));
        } else if (sortMode == SORT_HIGHEST) {
            Collections.sort(filtered, (a, b) -> b.amount.compareTo(a.amount));
        }

        itemList.removeAllViews();
        BigDecimal total = BigDecimal.ZERO;

        for (Expense e : filtered) {
            itemList.addView(buildExpenseCard(e));
            total = total.add(e.amount);
        }

        boolean isFiltered = !FILTER_ALL.equals(selectedSector)
                || selectedMonth >= 0 || !searchQuery.isEmpty();

        if (filtered.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            if (all.isEmpty()) {
                tvEmptyTitle.setText("No expense records yet");
                tvEmptySub.setText("Tap + Add above or add reliefs in Calculate Tax to see them here.");
            } else {
                tvEmptyTitle.setText("No matching expenses");
                tvEmptySub.setText("Try another search term, category, or month filter.");
            }
        } else {
            emptyState.setVisibility(View.GONE);
        }

        tvFooterLabel.setText(isFiltered ? "Filtered Expenses" : "Total Expenses");
        tvFooterAmount.setText(money(total));
        int count = filtered.size();
        tvRecordCount.setText(count == 1 ? "1 record" : count + " records");
    }

    private void refreshTaxRecords() {
        List<TaxRecord> all = TaxRecordStore.listAll(this);
        List<TaxRecord> filtered = new ArrayList<>();

        for (TaxRecord r : all) {
            if (!searchQuery.isEmpty()) {
                String haystack = (r.label + " " + r.year + " " + formatDateTime(r.savedMillis))
                        .toLowerCase(Locale.ENGLISH);
                if (!haystack.contains(searchQuery)) continue;
            }
            filtered.add(r);
        }

        if (sortMode == SORT_OLDEST) {
            Collections.sort(filtered, (a, b) -> Long.compare(a.savedMillis, b.savedMillis));
        } else if (sortMode == SORT_HIGHEST) {
            Collections.sort(filtered, (a, b) -> b.b28.abs().compareTo(a.b28.abs()));
        }

        itemList.removeAllViews();
        for (TaxRecord r : filtered) {
            itemList.addView(buildTaxRecordCard(r));
        }

        if (filtered.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            if (all.isEmpty()) {
                tvEmptyTitle.setText("No saved tax records yet");
                tvEmptySub.setText("Run Calculate Tax and tap SAVE RECORD to store your Form BE summary here.");
            } else {
                tvEmptyTitle.setText("No matching tax records");
                tvEmptySub.setText("Try another search keyword.");
            }
        } else {
            emptyState.setVisibility(View.GONE);
        }

        if (all.isEmpty()) {
            tvFooterLabel.setText("Latest Tax Estimate");
            tvFooterAmount.setText("RM 0.00");
        } else {
            TaxRecord latest = all.get(0); // listAll is newest first
            tvFooterLabel.setText("Latest · " + balanceLabel(latest.b28));
            tvFooterAmount.setText(money(latest.b28.abs()));
        }
        int count = filtered.size();
        tvRecordCount.setText(count == 1 ? "1 saved" : count + " saved");
    }

    // =====================================================================
    //  EXPENSE CARD & DIALOGS
    // =====================================================================

    private View buildExpenseCard(Expense e) {
        String sector = sectorForKey(e.fieldKey);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_ripple);
        card.setPadding(dp(16), dp(14), dp(12), dp(12));
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        cardLp.topMargin = dp(10);
        card.setLayoutParams(cardLp);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(topRow, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView tvName = new TextView(this);
        tvName.setText(e.name);
        tvName.setTextColor(color(R.color.tb_text_primary));
        tvName.setTextSize(15);
        tvName.setTypeface(null, Typeface.BOLD);
        topRow.addView(tvName, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView tvAmount = new TextView(this);
        tvAmount.setText(money(e.amount));
        tvAmount.setTextColor(color(R.color.tb_text_primary));
        tvAmount.setTextSize(15);
        tvAmount.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams amtLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        amtLp.leftMargin = dp(12);
        topRow.addView(tvAmount, amtLp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        botLp.topMargin = dp(6);
        card.addView(bottomRow, botLp);

        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(color(sectorColorRes(sector)));
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.rightMargin = dp(8);
        bottomRow.addView(dot, dotLp);

        TextView tvMeta = new TextView(this);
        boolean hasReceipt = e.receiptUri != null && !e.receiptUri.isEmpty();
        tvMeta.setText(hasReceipt
                ? formatDate(e.dateMillis) + "  ·  " + sector + "  ·  Receipt"
                : formatDate(e.dateMillis) + "  ·  " + sector);
        tvMeta.setTextColor(color(R.color.tb_text_secondary));
        tvMeta.setTextSize(12);
        bottomRow.addView(tvMeta, new LinearLayout.LayoutParams(0, WRAP, 1f));

        ImageView btnEdit = new ImageView(this);
        btnEdit.setImageResource(R.drawable.ic_edit);
        btnEdit.setPadding(dp(8), dp(8), dp(8), dp(8));
        btnEdit.setContentDescription("Edit expense");
        bottomRow.addView(btnEdit, new LinearLayout.LayoutParams(dp(36), dp(36)));

        ImageView btnDelete = new ImageView(this);
        btnDelete.setImageResource(R.drawable.ic_delete);
        btnDelete.setPadding(dp(8), dp(8), dp(8), dp(8));
        btnDelete.setContentDescription("Delete expense");
        LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        delLp.leftMargin = dp(4);
        bottomRow.addView(btnDelete, delLp);

        card.setOnClickListener(v -> showExpenseDetailDialog(e));
        btnEdit.setOnClickListener(v -> showExpenseDialog(e));
        btnDelete.setOnClickListener(v -> confirmDeleteExpense(e));

        return card;
    }

    private void showExpenseDetailDialog(Expense e) {
        String sector = sectorForKey(e.fieldKey);
        boolean hasReceipt = e.receiptUri != null && !e.receiptUri.isEmpty();

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(12), dp(20), dp(8));
        sv.addView(body);

        addDetailRow(body, "Amount", e.amount, true);
        addDetailText(body, "Date: " + formatDate(e.dateMillis), 13, false, R.color.tb_text_secondary, 8);
        addDetailText(body, "Sector: " + sector, 13, false, R.color.tb_text_secondary, 4);
        addDetailText(body, "Tax relief: " + reliefLabel(e.fieldKey), 13, false, R.color.tb_text_secondary, 4);
        addDetailText(body, "Receipt: " + (hasReceipt ? ReceiptHelper.displayName(e.receiptUri) : "None attached"),
                13, false, hasReceipt ? R.color.tb_green : R.color.tb_text_secondary, 6);

        if (hasReceipt) {
            android.widget.Button view = new android.widget.Button(this);
            view.setText("View receipt");
            body.addView(view);
            view.setOnClickListener(v -> ReceiptHelper.showPreviewDialog(this, e.receiptUri));
        }

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(e.name)
                .setView(sv)
                .setPositiveButton("Edit", (dlg, w) -> showExpenseDialog(e))
                .setNeutralButton("Delete", (dlg, w) -> confirmDeleteExpense(e))
                .setNegativeButton("Close", null)
                .create();
        d.setOnShowListener(dlg -> {
            if (d.getButton(AlertDialog.BUTTON_POSITIVE) != null)
                d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            if (d.getButton(AlertDialog.BUTTON_NEUTRAL) != null)
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(color(R.color.accent_red));
            if (d.getButton(AlertDialog.BUTTON_NEGATIVE) != null)
                d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));
        });
        d.show();
    }


    private void showExpenseDialog(Expense existing) {
        if (reliefOptions.isEmpty()) return;

        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        scroll.addView(box);

        int initialIdx = 0;
        if (existing != null) {
            for (int i = 0; i < reliefOptions.size(); i++) {
                if (reliefOptions.get(i).key.equals(existing.fieldKey)) {
                    initialIdx = i;
                    break;
                }
            }
        } else if (!FILTER_ALL.equals(selectedSector)) {
            for (int i = 0; i < reliefOptions.size(); i++) {
                if (reliefOptions.get(i).sector.equals(selectedSector)) {
                    initialIdx = i;
                    break;
                }
            }
        }
        final int[] chosenRelief = {initialIdx};

        TextView tvCategoryLabel = new TextView(this);
        tvCategoryLabel.setText("Tax relief category");
        tvCategoryLabel.setTextColor(color(R.color.tb_text_secondary));
        tvCategoryLabel.setTextSize(12);
        box.addView(tvCategoryLabel);

        TextView tvCategory = new TextView(this);
        tvCategory.setText(optionDisplay(reliefOptions.get(chosenRelief[0])));
        tvCategory.setTextColor(color(R.color.tb_text_primary));
        tvCategory.setTextSize(14);
        tvCategory.setGravity(Gravity.CENTER_VERTICAL);
        tvCategory.setBackgroundResource(R.drawable.bg_field);
        tvCategory.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        catLp.topMargin = dp(6);
        box.addView(tvCategory, catLp);

        String[] optionLabels = new String[reliefOptions.size()];
        for (int i = 0; i < reliefOptions.size(); i++) {
            optionLabels[i] = optionDisplay(reliefOptions.get(i));
        }

        tvCategory.setOnClickListener(v -> {
            AlertDialog picker = new AlertDialog.Builder(this)
                    .setTitle("Select category")
                    .setSingleChoiceItems(optionLabels, chosenRelief[0], (dlg, which) -> {
                        chosenRelief[0] = which;
                        tvCategory.setText(optionLabels[which]);
                        dlg.dismiss();
                    })
                    .setNegativeButton("Cancel", null)
                    .create();
            styleDialog(picker);
            picker.show();
        });

        EditText etName = makeEdit("Expense name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(MATCH, dp(48));
        nLp.topMargin = dp(10);
        box.addView(etName, nLp);

        EditText etAmount = makeEdit("Amount (RM)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(MATCH, dp(48));
        aLp.topMargin = dp(10);
        box.addView(etAmount, aLp);

        final long[] date = {existing != null ? existing.dateMillis
                : Math.min(System.currentTimeMillis(), ExpenseStore.YA_END)};

        TextView tvDate = new TextView(this);
        tvDate.setText(formatDate(date[0]));
        tvDate.setTextColor(color(R.color.tb_text_primary));
        tvDate.setTextSize(15);
        tvDate.setGravity(Gravity.CENTER_VERTICAL);
        tvDate.setBackgroundResource(R.drawable.bg_field);
        tvDate.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(MATCH, dp(48));
        dLp.topMargin = dp(10);
        box.addView(tvDate, dLp);

        // --- Optional Receipt Attachment + OCR ---
        TextView tvReceiptTitle = new TextView(this);
        tvReceiptTitle.setText("Attach receipt (optional · OCR reads price)");
        tvReceiptTitle.setTextColor(color(R.color.tb_text_secondary));
        tvReceiptTitle.setTextSize(12);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        rtLp.topMargin = dp(14);
        box.addView(tvReceiptTitle, rtLp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        brLp.topMargin = dp(8);
        box.addView(btnRow, brLp);

        View btnPhoto = makeReceiptButton("Take Photo", R.drawable.ic_camera);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        pLp.rightMargin = dp(6);
        btnRow.addView(btnPhoto, pLp);

        View btnFile = makeReceiptButton("Image / PDF", R.drawable.ic_document);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        fLp.leftMargin = dp(6);
        btnRow.addView(btnFile, fLp);

        TextView tvOcrStatus = new TextView(this);
        tvOcrStatus.setTextSize(12);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        stLp.topMargin = dp(8);
        box.addView(tvOcrStatus, stLp);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        actLp.topMargin = dp(6);
        box.addView(actionRow, actLp);

        TextView tvViewReceipt = new TextView(this);
        tvViewReceipt.setText("View receipt");
        tvViewReceipt.setTextColor(color(R.color.tb_green));
        tvViewReceipt.setTextSize(12);
        tvViewReceipt.setTypeface(null, Typeface.BOLD);
        tvViewReceipt.setPadding(0, dp(4), dp(16), dp(4));
        actionRow.addView(tvViewReceipt);

        TextView tvRemoveReceipt = new TextView(this);
        tvRemoveReceipt.setText("Remove");
        tvRemoveReceipt.setTextColor(color(R.color.accent_red));
        tvRemoveReceipt.setTextSize(12);
        tvRemoveReceipt.setPadding(0, dp(4), dp(8), dp(4));
        actionRow.addView(tvRemoveReceipt);

        final String[] receiptPath = {existing != null ? existing.receiptUri : ""};
        Runnable updateReceiptUi = () -> {
            boolean has = receiptPath[0] != null && !receiptPath[0].isEmpty();
            actionRow.setVisibility(has ? View.VISIBLE : View.GONE);
            if (!has) {
                tvOcrStatus.setText("Supports receipt photos or PDF files.");
                tvOcrStatus.setTextColor(color(R.color.tb_text_secondary));
            }
        };
        if (receiptPath[0] != null && !receiptPath[0].isEmpty()) {
            tvOcrStatus.setText("Attached: " + ReceiptHelper.displayName(receiptPath[0]));
            tvOcrStatus.setTextColor(color(R.color.tb_green));
        }
        updateReceiptUi.run();

        ReceiptPicker.Callback onPicked = savedPath -> {
            ReceiptHelper.deleteStaged(this, receiptPath[0]);
            receiptPath[0] = savedPath;
            actionRow.setVisibility(View.VISIBLE);
            tvOcrStatus.setText("Scanning receipt price with OCR...");
            tvOcrStatus.setTextColor(color(R.color.tb_amber));

            ReceiptHelper.scanPrice(this, savedPath, (price, raw, error) -> {
                if (price != null) {
                    etAmount.setText(price.toPlainString());
                    etAmount.setError(null);
                    tvOcrStatus.setText("OCR detected " + money(price)
                            + " — review or edit before saving.");
                    tvOcrStatus.setTextColor(color(R.color.tb_green));
                } else {
                    tvOcrStatus.setText("Receipt attached, but no price detected. Enter amount manually.");
                    tvOcrStatus.setTextColor(color(R.color.tb_amber));
                }
            });
        };

        btnPhoto.setOnClickListener(v -> receiptPicker.takePhoto(onPicked));
        btnFile.setOnClickListener(v -> receiptPicker.pickImageOrPdf(onPicked));
        tvViewReceipt.setOnClickListener(v -> ReceiptHelper.showPreviewDialog(this, receiptPath[0]));
        tvRemoveReceipt.setOnClickListener(v -> {
            ReceiptHelper.deleteStaged(this, receiptPath[0]);
            receiptPath[0] = "";
            updateReceiptUi.run();
        });

        TextView hint = new TextView(this);
        hint.setText("Tap category or date to change. Only 2025 dates count for YA 2025.");
        hint.setTextColor(color(R.color.tb_text_secondary));
        hint.setTextSize(11);
        hint.setPadding(0, dp(10), 0, 0);
        box.addView(hint);

        if (existing != null) {
            etName.setText(existing.name);
            etAmount.setText(existing.amount.toPlainString());
        }

        tvDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(date[0]);
            DatePickerDialog picker = new DatePickerDialog(this, (view, y, m, d) -> {
                Calendar c = Calendar.getInstance();
                c.set(y, m, d, 12, 0, 0);
                date[0] = c.getTimeInMillis();
                tvDate.setText(formatDate(date[0]));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMinDate(ExpenseStore.YA_START);
            picker.getDatePicker().setMaxDate(ExpenseStore.YA_END);
            picker.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add expense" : "Edit expense")
                .setView(scroll)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnDismissListener(ignored -> ReceiptHelper.deleteStaged(this, receiptPath[0]));
        final long expenseId = existing == null ? CloudAccount.newId() : existing.id;
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = etName.getText().toString().trim();
                if (name.isEmpty()) {
                    etName.setError("Required");
                    return;
                }
                BigDecimal amount;
                try {
                    String raw = etAmount.getText().toString().trim();
                    if (!TaxData.validNumber(raw, false)) throw new NumberFormatException();
                    amount = new BigDecimal(raw);
                    if (amount.signum() <= 0) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    etAmount.setError("Enter an amount above 0");
                    return;
                }

                ReliefOption opt = reliefOptions.get(chosenRelief[0]);
                long id = expenseId;
                Expense expense = new Expense(id, opt.key, name,
                        amount.setScale(2, RoundingMode.HALF_UP), date[0], receiptPath[0]);
                saveCloud(() -> ExpenseStore.save(this, expense), () -> {
                    refreshList();
                    Toast.makeText(this, existing == null ? "Expense added" : "Expense updated",
                            Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                });
            });
        });
        dialog.show();
    }

    private View makeReceiptButton(String label, int iconRes) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setBackgroundResource(R.drawable.bg_field);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setPadding(dp(10), 0, dp(10), 0);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(color(R.color.tb_green));
        btn.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color(R.color.tb_text_primary));
        tv.setTextSize(12);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.leftMargin = dp(6);
        btn.addView(tv, lp);
        return btn;
    }


    private void confirmDeleteExpense(Expense e) {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Delete expense?")
                .setMessage(e.name + " (" + money(e.amount) + ")")
                .setPositiveButton("Delete", (dlg, w) -> {
                    saveCloud(() -> {
                        JSONObject patch = new JSONObject();
                        ExpenseStore.remove(patch, e);
                        return patch;
                    }, () -> {
                        refreshList();
                        Toast.makeText(this, "Expense deleted", Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("Cancel", null)
                .create();
        styleDialog(d);
        d.show();
    }

    // =====================================================================
    //  TAX RECORD CARD & FULL SUMMARY DIALOG
    // =====================================================================

    private View buildTaxRecordCard(TaxRecord r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_ripple);
        card.setPadding(dp(16), dp(14), dp(12), dp(12));
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        cardLp.topMargin = dp(10);
        card.setLayoutParams(cardLp);

        // Header: label + YA badge
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(r.label);
        tvLabel.setTextColor(color(R.color.tb_text_primary));
        tvLabel.setTextSize(15);
        tvLabel.setTypeface(null, Typeface.BOLD);
        header.addView(tvLabel, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView tvYear = new TextView(this);
        tvYear.setText(r.year);
        tvYear.setTextColor(color(R.color.tb_green));
        tvYear.setTextSize(11);
        tvYear.setTypeface(null, Typeface.BOLD);
        tvYear.setBackgroundResource(R.drawable.bg_chip_selected);
        tvYear.setPadding(dp(10), dp(4), dp(10), dp(4));
        header.addView(tvYear, new LinearLayout.LayoutParams(WRAP, WRAP));

        // Main balance figure
        TextView tvBalanceCaption = new TextView(this);
        tvBalanceCaption.setText(balanceLabel(r.b28));
        tvBalanceCaption.setTextColor(color(R.color.tb_text_secondary));
        tvBalanceCaption.setTextSize(11);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        capLp.topMargin = dp(8);
        card.addView(tvBalanceCaption, capLp);

        TextView tvBalance = new TextView(this);
        tvBalance.setText(money(r.b28.abs()));
        tvBalance.setTextColor(color(R.color.tb_green));
        tvBalance.setTextSize(22);
        tvBalance.setTypeface(null, Typeface.BOLD);
        card.addView(tvBalance, new LinearLayout.LayoutParams(WRAP, WRAP));

        // 3-column mini summary: Income | Reliefs | Chargeable
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        statsLp.topMargin = dp(10);
        card.addView(stats, statsLp);

        stats.addView(miniStat("Income", money(r.b6)), new LinearLayout.LayoutParams(0, WRAP, 1f));
        stats.addView(miniStat("Reliefs", money(r.b13)), new LinearLayout.LayoutParams(0, WRAP, 1f));
        stats.addView(miniStat("Chargeable", money(r.b14)), new LinearLayout.LayoutParams(0, WRAP, 1f));

        // Divider
        View div = new View(this);
        div.setBackgroundColor(color(R.color.tb_card_stroke));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(MATCH, dp(1));
        divLp.topMargin = dp(10);
        card.addView(div, divLp);

        // Footer: saved timestamp + Rename & Delete buttons
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        footLp.topMargin = dp(6);
        card.addView(footer, footLp);

        TextView tvSaved = new TextView(this);
        tvSaved.setText("Saved " + formatDateTime(r.savedMillis));
        tvSaved.setTextColor(color(R.color.tb_text_secondary));
        tvSaved.setTextSize(11);
        footer.addView(tvSaved, new LinearLayout.LayoutParams(0, WRAP, 1f));

        ImageView btnRename = new ImageView(this);
        btnRename.setImageResource(R.drawable.ic_edit);
        btnRename.setPadding(dp(8), dp(8), dp(8), dp(8));
        btnRename.setContentDescription("Rename record");
        footer.addView(btnRename, new LinearLayout.LayoutParams(dp(36), dp(36)));

        ImageView btnDelete = new ImageView(this);
        btnDelete.setImageResource(R.drawable.ic_delete);
        btnDelete.setPadding(dp(8), dp(8), dp(8), dp(8));
        btnDelete.setContentDescription("Delete record");
        LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        delLp.leftMargin = dp(4);
        footer.addView(btnDelete, delLp);

        card.setOnClickListener(v -> showTaxRecordDetailDialog(r));
        btnRename.setOnClickListener(v -> showRenameRecordDialog(r));
        btnDelete.setOnClickListener(v -> confirmDeleteRecord(r));

        return card;
    }

    private View miniStat(String label, String value) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(color(R.color.tb_text_secondary));
        l.setTextSize(11);
        col.addView(l);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(color(R.color.tb_text_primary));
        v.setTextSize(12);
        v.setTypeface(null, Typeface.BOLD);
        col.addView(v);

        return col;
    }

    private void showTaxRecordDetailDialog(TaxRecord r) {
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(12), dp(20), dp(8));
        sv.addView(body);

        addDetailText(body, r.year + "  ·  Saved " + formatDateTime(r.savedMillis),
                12, false, R.color.tb_text_secondary, 0);
        addDetailText(body, balanceLabel(r.b28), 12, false, R.color.tb_text_secondary, 12);
        addDetailText(body, money(r.b28.abs()), 26, true, R.color.tb_green, 2);
        if (r.b26.signum() > 0) {
            addDetailText(body, "Tax repayable before payments (B26): " + money(r.b26),
                    12, false, R.color.tb_text_secondary, 4);
        }

        JSONObject stored=cloud.group("history").optJSONObject("r"+r.id);
        JSONObject snapshot=stored==null?null:stored.optJSONObject("inputs");
        if(snapshot!=null){
            TextView facts=new TextView(this);
            StringBuilder lines=new StringBuilder();
            java.util.Set<String> seen=new java.util.HashSet<>();
            for(TaxCatalog.Section group:TaxCatalog.sections())for(TaxCatalog.Item item:group.items)for(TaxCatalog.Field field:item.fields){
                String value=snapshot.optString(field.key,"");
                if(seen.add(field.key)&&TaxData.num(value).signum()!=0)lines.append(field.label).append(" · ").append(value).append("\n");
            }
            facts.setText(lines);facts.setVisibility(View.GONE);
            body.addView(Shell.action(this,"Inputs used in this estimate",()->facts.setVisibility(facts.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE)));
            body.addView(facts);
        }
        addDetailText(body, "Summary", 14, true, R.color.tb_text_primary, 16);
        addDetailRow(body, "Total income (B6)", r.b6, false);
        if (r.b7.signum() > 0) addDetailRow(body, "Approved investment exemption (B7)", r.b7, false);
        addDetailRow(body, "Donations (B9)", r.b9, false);
        addDetailRow(body, "Personal relief (B13)", r.b13, false);
        addDetailRow(body, "Chargeable income (B14)", r.b14, true);
        addDetailRow(body, "Tax on dividends (B16)", r.b16, false);
        addDetailRow(body, "Tax on other income (B18)", r.b18, false);
        addDetailRow(body, "Income tax (B19)", r.b19, true);
        addDetailRow(body, "Rebates and zakat (B21)", r.b21, false);
        addDetailRow(body, "Tax charged (B22)", r.b22, false);
        if (r.credits.signum() > 0) addDetailRow(body, "Tax credits (B23 + B24)", r.credits, false);
        addDetailRow(body, "Tax already paid (B27)", r.b27, false);

        if (!r.reliefs.isEmpty()) {
            addDetailText(body, "Relief breakdown", 14, true, R.color.tb_text_primary, 16);
            for (Map.Entry<String, BigDecimal> e : r.reliefs.entrySet()) {
                addDetailRow(body, e.getKey(), e.getValue(), false);
            }
        }

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(r.label)
                .setView(sv)
                .setPositiveButton("Rename", (dlg, w) -> showRenameRecordDialog(r))
                .setNeutralButton("Delete", (dlg, w) -> confirmDeleteRecord(r))
                .setNegativeButton("Close", null)
                .create();
        d.setOnShowListener(dlg -> {
            if (d.getButton(AlertDialog.BUTTON_POSITIVE) != null)
                d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            if (d.getButton(AlertDialog.BUTTON_NEUTRAL) != null)
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(color(R.color.accent_red));
            if (d.getButton(AlertDialog.BUTTON_NEGATIVE) != null)
                d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));
        });
        d.show();
    }

    private void showRenameRecordDialog(TaxRecord r) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), 0);

        EditText etLabel = makeEdit("Record name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etLabel.setText(r.label);
        etLabel.setSelection(r.label.length());
        box.addView(etLabel, new LinearLayout.LayoutParams(MATCH, dp(48)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Rename tax record")
                .setView(box)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String label = etLabel.getText().toString().trim();
                if (label.isEmpty()) {
                    etLabel.setError("Required");
                    return;
                }
                TaxRecord renamed = r.withLabel(label);
                saveCloud(() -> new JSONObject().put("records/history/r"+r.id+"/label",renamed.label), () -> {
                    refreshList();
                    Toast.makeText(this, "Record renamed", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                });
            });
        });
        dialog.show();
    }

    private void confirmDeleteRecord(TaxRecord r) {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Delete tax record?")
                .setMessage(r.label + " (" + money(r.b28.abs()) + ")")
                .setPositiveButton("Delete", (dlg, w) -> {
                    saveCloud(() -> new JSONObject().put("records/history/r" + r.id, JSONObject.NULL), () -> {
                        refreshList();
                        Toast.makeText(this, "Tax record deleted", Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("Cancel", null)
                .create();
        styleDialog(d);
        d.show();
    }

    // =====================================================================
    //  HELPERS
    // =====================================================================

    private String balanceLabel(BigDecimal b28) {
        int sign = b28.signum();
        return sign > 0 ? "Estimated balance payable"
                : sign < 0 ? "Tax paid in excess" : "No balance";
    }

    private void addDetailText(LinearLayout parent, String text, int sp, boolean bold,
                               int colorRes, int topMarginDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color(colorRes));
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(topMarginDp);
        parent.addView(tv, lp);
    }

    private void addDetailRow(LinearLayout parent, String label, BigDecimal value, boolean bold) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        rowLp.topMargin = dp(7);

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
            l.setTypeface(null, Typeface.BOLD);
            v.setTypeface(null, Typeface.BOLD);
        }
        row.addView(v, new LinearLayout.LayoutParams(WRAP, WRAP));

        parent.addView(row, rowLp);
    }

    private String optionDisplay(ReliefOption opt) {
        return opt.sector + " — " + opt.label;
    }

    private EditText makeEdit(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setInputType(inputType);
        et.setHint(hint);
        et.setHintTextColor(color(R.color.tb_text_secondary));
        et.setTextColor(color(R.color.tb_text_primary));
        et.setTextSize(15);
        et.setSingleLine(true);
        et.setBackgroundResource(R.drawable.bg_field);
        et.setPadding(dp(14), 0, dp(14), 0);
        return et;
    }

    private void styleDialog(AlertDialog dialog) {
        dialog.setOnShowListener(d -> {
            if (dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null)
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color(R.color.tb_green));
            if (dialog.getButton(AlertDialog.BUTTON_NEGATIVE) != null)
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(R.color.tb_text_secondary));
        });
    }

    private String formatDate(long ms) {
        return new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(new Date(ms));
    }

    private String formatDateTime(long ms) {
        return new SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH).format(new Date(ms));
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
