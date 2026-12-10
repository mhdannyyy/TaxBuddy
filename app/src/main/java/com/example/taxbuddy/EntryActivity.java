package com.example.taxbuddy;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import org.json.JSONObject;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ScrollView;


import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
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
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EntryActivity extends CloudActivity {

    public static final String EXTRA_ITEM = "item_id";

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** One expense list (with its progress bar) on the page. */
    private static class Block {
        TaxCatalog.Field field;
        TextView tvProgress;
        ProgressBar bar;
        LinearLayout list;
    }

    private TaxCatalog.Item item;
    private ReceiptPicker receiptPicker;

    private LinearLayout fieldsLayout;
    private final Map<String, EditText> edits = new HashMap<>();
    private final Map<String, RadioGroup> groups = new HashMap<>();
    private final Map<String, SwitchCompat> switches = new HashMap<>();
    private final List<Block> blocks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        receiptPicker = new ReceiptPicker(this);
    }

    @Override protected void showRecords() {


        item = TaxCatalog.findItem(getIntent().getStringExtra(EXTRA_ITEM));
        if (item == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_entry);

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

        ((TextView) findViewById(R.id.tvTitle)).setText(item.title);
        TextView tvNote = findViewById(R.id.tvNote);
        if (item.note.isEmpty()) tvNote.setVisibility(View.GONE);
        else tvNote.setText(item.note);

        fieldsLayout = findViewById(R.id.fields);
        boolean hasExpenses = false;
        for (TaxCatalog.Field f : item.fields) {
            if(f.key.equals("disSpouse") && (!"1".equals(TaxData.get(this,"joint")) || !"1".equals(TaxData.get(this,"marital"))))continue;
            addField(f);
            if (f.type == TaxCatalog.EXPENSE) hasExpenses = true;
        }

        draftStatus=new TextView(this);
        draftStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        fieldsLayout.addView(draftStatus);
        for(Map.Entry<String,EditText> field:edits.entrySet())field.getValue().addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence text,int start,int count,int after){}
            public void onTextChanged(CharSequence text,int start,int before,int count){changed(field.getKey());}
            public void afterTextChanged(android.text.Editable text){}
        });
        Runnable updateBranches=()->{
            if(groups.containsKey("invType")){
                RadioGroup types=groups.get("invType");
                boolean enabled=types.getCheckedRadioButtonId()!=types.getChildAt(0).getId();
                showAmount("invAmt",enabled);
            }
            if(switches.containsKey("homeEligible")){
                boolean enabled=switches.get("homeEligible").isChecked();
                for(String key:new String[]{"homePrice","homeInterest","homeAllInterest"})showAmount(key,enabled);
            }
        };
        updateBranches.run();
        for(Map.Entry<String,RadioGroup> group:groups.entrySet())group.getValue().setOnCheckedChangeListener((g,id)->{updateBranches.run();changed(group.getKey());});
        for(Map.Entry<String,SwitchCompat> toggle:switches.entrySet())toggle.getValue().setOnCheckedChangeListener((v,on)->{updateBranches.run();changed(toggle.getKey());});
        TextView btnSave = findViewById(R.id.btnSave);
        if (hasExpenses) btnSave.setText("DONE"); // expenses save as you add them

        findViewById(R.id.btnBack).setOnClickListener(v -> save());
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){save();}
        });
        btnSave.setOnClickListener(v -> save());
        findViewById(R.id.tvClear).setOnClickListener(v -> confirmClear());
    }

    // =====================================================================
    //  FIELDS
    // =====================================================================

    private void showAmount(String key, boolean visible){
        EditText field=edits.get(key);
        if(field==null)return;
        int visibility=visible?View.VISIBLE:View.GONE;
        field.setVisibility(visibility);
        int index=fieldsLayout.indexOfChild(field);
        if(index>0)fieldsLayout.getChildAt(index-1).setVisibility(visibility);
    }

    private void addField(TaxCatalog.Field f) {
        String saved = TaxData.get(this, f);

        if (f.type == TaxCatalog.TOGGLE) {
            SwitchCompat sc = new SwitchCompat(this);
            sc.setText(f.label);
            sc.setTextColor(color(R.color.tb_text_primary));
            sc.setTextSize(14);
            sc.setChecked("1".equals(saved));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.topMargin = dp(16);
            fieldsLayout.addView(sc, lp);
            switches.put(f.key, sc);
            return;
        }

        TextView label = new TextView(this);
        label.setText(f.label);
        label.setTextColor(color(R.color.tb_text_secondary));
        label.setTextSize(13);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        labelLp.topMargin = dp(16);
        labelLp.bottomMargin = dp(6);
        fieldsLayout.addView(label, labelLp);

        if (f.type == TaxCatalog.EXPENSE) {
            addExpenseBlock(f);
        } else if (f.type == TaxCatalog.CHOICE) {
            RadioGroup rg = new RadioGroup(this);
            int current = TaxData.num(saved).intValue();
            for (int i = 0; i < f.options.length; i++) {
                RadioButton rb = new RadioButton(this);
                rb.setText(f.options[i]);
                rb.setTextColor(color(R.color.tb_text_primary));
                rb.setTextSize(14);
                rb.setButtonTintList(ColorStateList.valueOf(color(R.color.tb_green)));
                rb.setPadding(dp(8), dp(10), dp(8), dp(10));
                rg.addView(rb, new RadioGroup.LayoutParams(MATCH, WRAP));
                if (i == current) rb.setChecked(true);
            }
            fieldsLayout.addView(rg, new LinearLayout.LayoutParams(MATCH, WRAP));
            groups.put(f.key, rg);
        } else {
            boolean isCount = f.type == TaxCatalog.COUNT;
            EditText et = makeEdit(isCount ? "0" : "0.00", isCount
                    ? InputType.TYPE_CLASS_NUMBER
                    : InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            if (f.key.equals("kidsU18") || f.key.equals("kidsHigh")) et.setHint("Number of children");
            et.setText(saved);
            fieldsLayout.addView(et, new LinearLayout.LayoutParams(MATCH, dp(50)));
            edits.put(f.key, et);
        }
    }

    private EditText makeEdit(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setInputType(inputType);
        et.setHint(hint);
        et.setHintTextColor(color(R.color.tb_text_secondary));
        et.setTextColor(color(R.color.tb_text_primary));
        et.setTextSize(16);
        et.setSingleLine(true);
        et.setBackgroundResource(R.drawable.bg_field);
        et.setPadding(dp(14), 0, dp(14), 0);
        return et;
    }

    // =====================================================================
    //  EXPENSE LIST + PROGRESS BAR
    // =====================================================================

    private void addExpenseBlock(TaxCatalog.Field f) {
        Block block = new Block();
        block.field = f;

        block.tvProgress = new TextView(this);
        block.tvProgress.setTextSize(12);
        block.tvProgress.setTextColor(color(R.color.tb_text_secondary));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        pLp.bottomMargin = dp(6);
        fieldsLayout.addView(block.tvProgress, pLp);

        block.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        block.bar.setIndeterminate(false);
        block.bar.setMax(100);
        block.bar.setProgressDrawable(ContextCompat.getDrawable(this, R.drawable.bg_progress));
        fieldsLayout.addView(block.bar, new LinearLayout.LayoutParams(MATCH, dp(8)));

        block.list = new LinearLayout(this);
        block.list.setOrientation(LinearLayout.VERTICAL);
        fieldsLayout.addView(block.list, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView add = new TextView(this);
        add.setText("+ Add expense");
        add.setTextColor(color(R.color.tb_green));
        add.setTextSize(14);
        add.setTypeface(add.getTypeface(), Typeface.BOLD);
        add.setGravity(Gravity.CENTER);
        add.setBackgroundResource(R.drawable.bg_field);
        add.setClickable(true);
        add.setFocusable(true);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(MATCH, dp(46));
        aLp.topMargin = dp(10);
        fieldsLayout.addView(add, aLp);
        add.setOnClickListener(v -> showExpenseDialog(block, null));

        blocks.add(block);
        refreshBlock(block);
    }

    private void refreshBlock(Block block) {
        TaxCatalog.Field f = block.field;
        List<Expense> items = ExpenseStore.list(this, f.key);

        BigDecimal total = BigDecimal.ZERO;
        for (Expense e : items) total = total.add(e.amount);

        block.list.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No expenses yet");
            empty.setTextColor(color(R.color.tb_text_secondary));
            empty.setTextSize(12);
            empty.setTypeface(empty.getTypeface(), Typeface.ITALIC);
            empty.setPadding(0, dp(10), 0, 0);
            block.list.addView(empty);
        }
        for (Expense e : items) block.list.addView(expenseRow(block, e));

        if (f.cap > 0) {
            BigDecimal cap = BigDecimal.valueOf(f.cap);
            int pct = total.multiply(BigDecimal.valueOf(100))
                    .divide(cap, 0, RoundingMode.DOWN)
                    .min(BigDecimal.valueOf(100)).intValue();
            block.bar.setVisibility(View.VISIBLE);
            block.bar.setProgress(pct);

            if (total.compareTo(cap) > 0) {
                block.tvProgress.setText(money(total) + " / " + money(cap) + "  ·  "
                        + money(total.subtract(cap)) + " over the limit is not counted");
                block.tvProgress.setTextColor(color(R.color.tb_amber));
            } else {
                block.tvProgress.setText(money(total) + " / " + money(cap));
                block.tvProgress.setTextColor(color(R.color.tb_text_secondary));
            }
        } else {
            block.bar.setVisibility(View.GONE);
            block.tvProgress.setText("Total " + money(total));
        }
    }

    private View expenseRow(Block block, Expense e) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_field);
        row.setPadding(dp(14), dp(10), dp(10), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView name = new TextView(this);
        name.setText(e.name);
        name.setTextColor(color(R.color.tb_text_primary));
        name.setTextSize(14);
        name.setTypeface(name.getTypeface(), Typeface.BOLD);
        left.addView(name);

        TextView date = new TextView(this);
        boolean hasReceipt = e.receiptUri != null && !e.receiptUri.isEmpty();
        date.setText(hasReceipt
                ? formatDate(e.dateMillis) + "  ·  Receipt attached"
                : formatDate(e.dateMillis));
        date.setTextColor(color(R.color.tb_text_secondary));
        date.setTextSize(11);
        left.addView(date);

        TextView amount = new TextView(this);
        amount.setText(money(e.amount));
        amount.setTextColor(color(R.color.tb_text_primary));
        amount.setTextSize(13);
        amount.setTypeface(amount.getTypeface(), Typeface.BOLD);
        row.addView(amount, new LinearLayout.LayoutParams(WRAP, WRAP));

        ImageView trash = new ImageView(this);
        trash.setImageResource(R.drawable.ic_delete);
        trash.setPadding(dp(8), dp(8), dp(8), dp(8));
        trash.setContentDescription("Delete expense");
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        tLp.leftMargin = dp(6);
        row.addView(trash, tLp);

        row.setOnClickListener(v -> showExpenseDialog(block, e));
        trash.setOnClickListener(v -> {
            AlertDialog d = new AlertDialog.Builder(this)
                    .setTitle("Delete expense?")
                    .setMessage(e.name + " (" + money(e.amount) + ")")
                    .setPositiveButton("Delete", (dlg, w) -> {
                        saveCloud(() -> {
                        JSONObject patch = new JSONObject();
                        ExpenseStore.remove(patch, e);
                        return patch;
                    }, () -> {
                            refreshBlock(block);
                    });
                    })
                    .setNegativeButton("Cancel", null)
                    .create();
            styleDialog(d);
            d.show();
        });
        return row;
    }

    private void showExpenseDialog(Block block, Expense existing) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        scroll.addView(box);

        EditText etName = makeEdit("Expense name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText etAmount = makeEdit("Amount (RM)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(etName, new LinearLayout.LayoutParams(MATCH, dp(48)));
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
        hint.setText("Tap the date to change it. Only 2025 dates count for YA 2025.");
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
                long id = expenseId;
                Expense expense = new Expense(id, block.field.key, name,
                        amount.setScale(2, RoundingMode.HALF_UP), date[0], receiptPath[0]);
                saveCloud(() -> ExpenseStore.save(this, expense), () -> {
                    refreshBlock(block);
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


    // =====================================================================
    //  SAVE / CLEAR
    // =====================================================================

    private final android.os.Handler draftHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable autoSave=()->writeDraft(false);
    private TextView draftStatus;
    private long revision;
    private boolean dirty;

    private final Map<String,Long> editedFields=new HashMap<>();

    private void changed(String key){
        editedFields.put(key,revision+1);
        dirty=true;
        revision++;
        draftStatus.setText("Editing…");
        draftHandler.removeCallbacks(autoSave);
        draftHandler.postDelayed(autoSave,750);
    }

    @Override protected void onPause(){
        draftHandler.removeCallbacks(autoSave);
        if(dirty && !isFinishing())writeDraft(false);
        super.onPause();
    }

    private void save(){writeDraft(true);}

    private void writeDraft(boolean leave) {
        draftHandler.removeCallbacks(autoSave);
        Map<String, String> pending = new HashMap<>();
        for (TaxCatalog.Field f : item.fields) {
            if (f.type == TaxCatalog.EXPENSE) {
                continue; // already saved as expenses were added
            } else if (f.type == TaxCatalog.AMOUNT || f.type == TaxCatalog.COUNT) {
                EditText et = edits.get(f.key);
                if(et.getVisibility()!=View.VISIBLE)continue;
                String s = et.getText().toString().trim();
                boolean whole = f.type == TaxCatalog.COUNT;
                if (!TaxData.validNumber(s, whole)) {
                    et.setError(whole ? "Enter a whole number of up to 15 digits."
                            : "Use up to 15 digits before the decimal point and up to two after it.");
                    et.requestFocus();
                    return;
                }
                pending.put(f.key, s);
            } else if (f.type == TaxCatalog.CHOICE) {
                RadioGroup rg = groups.get(f.key);
                int idx = 0;
                for (int i = 0; i < rg.getChildCount(); i++) {
                    if (((RadioButton) rg.getChildAt(i)).isChecked()) idx = i;
                }
                pending.put(f.key, String.valueOf(idx));
            } else {
                if(switches.containsKey(f.key))pending.put(f.key, switches.get(f.key).isChecked() ? "1" : "");
            }
        }

        JSONObject patch=new JSONObject();
        try{
            for(Map.Entry<String,String> e:pending.entrySet()){
                if(editedFields.containsKey(e.getKey()))
                    patch.put("records/inputs/"+e.getKey(),e.getValue().isEmpty()?JSONObject.NULL:e.getValue());
            }
        }catch(org.json.JSONException invalid){return;}
        final long version=revision;
        dirty=false;
        if(leave){if(patch.length()==0)finish();else saveCloud(()->patch,this::finish);return;}
        draftStatus.setText("Saving draft…");
        IO.execute(()->{
            try{
                cloud.write(patch);
                runOnUiThread(()->{
                    if(isDestroyed() || isFinishing())return;
                    try{cloud.apply(patch);}catch(Exception invalid){return;}
                    editedFields.entrySet().removeIf(entry->entry.getValue()<=version);
                    if(version==revision)draftStatus.setText("Draft saved");
                });
            }catch(Exception offline){runOnUiThread(()->{
                if(!isDestroyed() && version==revision){dirty=true;draftStatus.setText("Draft could not be saved. Check your connection and tap Save.");}
            });}
        });
    }

    private void confirmClear() {
        if (blocks.isEmpty()) {
            clearItem();
            return;
        }
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Clear this item?")
                .setMessage("All expenses listed on this page will be deleted.")
                .setPositiveButton("Clear", (dlg, w) -> clearItem())
                .setNegativeButton("Cancel", null)
                .create();
        styleDialog(d);
        d.show();
    }

    private void clearItem() {
        draftHandler.removeCallbacks(autoSave);dirty=false;revision++;
        saveCloud(() -> {
            JSONObject patch = new JSONObject();
            for (TaxCatalog.Field f : item.fields) {
                patch.put("records/inputs/" + f.key, JSONObject.NULL);
                if (f.type == TaxCatalog.EXPENSE)
                    for (Expense expense : ExpenseStore.list(this, f.key)) ExpenseStore.remove(patch, expense);
            }
            return patch;
        }, this::finish);
    }

    // =====================================================================
    //  HELPERS
    // =====================================================================

    /** Dark theme's default dialog buttons are purple; use the app's colours. */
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
