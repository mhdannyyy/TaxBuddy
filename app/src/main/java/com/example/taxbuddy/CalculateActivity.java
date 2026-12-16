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
import android.widget.Button;
import android.widget.FrameLayout;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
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
        Shell.attach(this,2);

        View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        controller.setAppearanceLightStatusBars(Shell.light(this));
        controller.setAppearanceLightNavigationBars(Shell.light(this));

        scroll = findViewById(R.id.scroll);
        sections = findViewById(R.id.sections);
        resultCard = findViewById(R.id.resultCard);
        resultContainer = findViewById(R.id.resultContainer);

        setupStageControls();
        findViewById(R.id.btnCalculate).setOnClickListener(v -> calculate());
        findViewById(R.id.tvReset).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Clear this draft?").setMessage("Saved History records will still be available.")
                .setPositiveButton("Clear draft",(d,w)->resetAll()).setNegativeButton("Cancel",null).show());
    }

    private static final String[] STAGES={"Income","Personal information","Tax reliefs","Payments and rebates","Review your estimate"};
    private int stage;
    private long submittedId;

    @Override protected void refreshRecords() {
        stage=Math.max(0, Math.min(4,cloud.group("draft").optInt("stage")));
        drawStage();
        resultCard.setVisibility(View.GONE);
    }

    private void move(int next){
        saveCloud(()->new JSONObject().put("records/draft/stage",next),()->{
            stage=next;drawStage();resultCard.setVisibility(View.GONE);scroll.scrollTo(0,0);
        });
    }

    private static final String[] HINTS = {
            "Enter your employment income and select any other income you received in 2025.",
            "Check your personal details and add any dependants.",
            "Open a category to enter eligible expenses, donations and reliefs.",
            "Add your rebates, tax credits and payments already made for 2025.",
            "Tap a field to check or change it before calculating your estimate."
    };
    private static final int EMERALD = 0xff059669;

    private void stylePill(TextView label) {
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(24));
        pill.setColor(Shell.light(this) ? 0xffecfdf5 : 0xff064e3b);
        label.setBackground(pill);
        label.setTextColor(Shell.light(this) ? 0xff065f46 : 0xffa7f3d0);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setPadding(dp(9), dp(4), dp(9), dp(4));
    }

    private void styleAction(Button button, boolean primary) {
        GradientDrawable shape = Shell.surface(this, R.color.tb_card, 32);
        if (primary) shape.setColor(0xff047857);
        else shape.setStroke(dp(1), color(R.color.tb_card_stroke));
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x25059669), shape, null));
        button.setTextColor(color(primary ? R.color.tb_on_action : R.color.tb_text_primary));
        button.setTextSize(14);
        button.setMinHeight(dp(48));
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        button.setElevation(0);
        button.setStateListAnimator(null);
    }

    private void setupStageControls() {
        stylePill(findViewById(R.id.calculatorYear));
        stylePill(findViewById(R.id.stageStatus));
        Button back = findViewById(R.id.stageBack);
        Button next = findViewById(R.id.stageContinue);
        styleAction(back, false);
        styleAction(next, true);
        styleAction(findViewById(R.id.btnCalculate), true);
        android.graphics.drawable.Drawable arrow = ContextCompat.getDrawable(this, R.drawable.ic_account_back).mutate();
        arrow.setTint(color(R.color.tb_on_action));
        android.graphics.drawable.RotateDrawable forward = new android.graphics.drawable.RotateDrawable();
        forward.setDrawable(arrow);
        forward.setFromDegrees(0);
        forward.setToDegrees(180);
        forward.setLevel(10000);
        next.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, forward, null);
        next.setPaddingRelative(dp(26), dp(10), dp(14), dp(10));
        back.setOnClickListener(v -> move(stage - 1));
        next.setOnClickListener(v -> move(stage + 1));
        findViewById(R.id.calculatorUp).setOnClickListener(v -> {
            if (stage > 0) move(stage - 1);
            else getOnBackPressedDispatcher().onBackPressed();
        });

        LinearLayout track = findViewById(R.id.stageTrack);
        for (int i = 0; i < STAGES.length; i++) {
            final int target = i;
            FrameLayout hitArea = new FrameLayout(this);
            hitArea.setFocusable(true);
            hitArea.setBackgroundResource(android.R.drawable.list_selector_background);
            hitArea.setContentDescription("Step " + (i + 1) + " of 5 · " + STAGES[i]);
            hitArea.setOnClickListener(v -> {
                if (target != stage) move(target);
            });
            View segment = new View(this);
            FrameLayout.LayoutParams line = new FrameLayout.LayoutParams(MATCH, dp(6), Gravity.CENTER);
            line.setMargins(dp(4), 0, dp(4), 0);
            hitArea.addView(segment, line);
            track.addView(hitArea, new LinearLayout.LayoutParams(0, MATCH, 1));
        }
    }

    private void updateStageHeader() {
        TextView title = findViewById(R.id.stageName);
        TextView status = findViewById(R.id.stageStatus);
        TextView count = findViewById(R.id.stageCount);
        String counter = "Step " + (stage + 1) + " of 5";
        title.setText(STAGES[stage]);
        title.setContentDescription(counter + " · " + STAGES[stage]);
        count.setText(counter);
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        status.setText(stage == 4 ? "REVIEW" : "IN PROGRESS");
        LinearLayout track = findViewById(R.id.stageTrack);
        title.setMaxWidth(Math.max(dp(80), Math.min(dp(840), getResources().getDisplayMetrics().widthPixels)
                - dp(60) - (int) count.getPaint().measureText(counter)
                - (int) status.getPaint().measureText(status.getText().toString()) - status.getPaddingStart() * 2));
        ((TextView) findViewById(R.id.stageHint)).setText(HINTS[stage]);
        int inactive = Shell.light(this) ? 0xffe2e8f0 : 0xff334155;
        for (int i = 0; i < STAGES.length; i++) {
            FrameLayout hitArea = (FrameLayout) track.getChildAt(i);
            hitArea.setSelected(i == stage);
            View segment = hitArea.getChildAt(0);
            int targetColor = i <= stage ? EMERALD : inactive;
            GradientDrawable line = new GradientDrawable();
            line.setCornerRadius(dp(3));
            if (segment.getBackground() instanceof GradientDrawable && Shell.motion(this)) {
                GradientDrawable previous = (GradientDrawable) segment.getBackground();
                int startColor = previous.getColor().getDefaultColor();
                line.setColor(startColor);
                android.animation.ValueAnimator fade = android.animation.ValueAnimator.ofArgb(startColor, targetColor);
                fade.addUpdateListener(animation -> line.setColor((int) animation.getAnimatedValue()));
                fade.setDuration(300).start();
            } else {
                line.setColor(targetColor);
            }
            segment.setBackground(line);
        }
        View back = findViewById(R.id.stageBack);
        back.setEnabled(stage > 0);
        back.setAlpha(stage == 0 ? 0.4f : 1f);
        findViewById(R.id.stageContinue).setVisibility(stage < 4 ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnCalculate).setVisibility(stage == 4 ? View.VISIBLE : View.GONE);
    }

    private LinearLayout fieldCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(MATCH, WRAP);
        layout.topMargin = dp(12);
        sections.addView(card, layout);
        return card;
    }

    private void drawStage(){
        sections.removeAllViews();
        summaryViews.clear();
        updateStageHeader();
        java.util.List<TaxCatalog.Section> groups=TaxCatalog.sections();
        switch(stage){
            case 0:
                addItemRow(fieldCard(), TaxCatalog.findItem("b1"));
                LinearLayout sources = fieldCard();
                for(String key:new String[]{"b2","b3","b4","b5"}){
                    TaxCatalog.Item item=TaxCatalog.findItem(key);
                    android.widget.CheckBox include=new android.widget.CheckBox(this);include.setText(item.title);
                    boolean on=cloud.group("draft").optBoolean("include_"+key,!TaxData.get(this,key).isEmpty());
                    include.setChecked(on);
                    include.setTextColor(color(R.color.tb_text_primary));
                    include.setButtonTintList(ColorStateList.valueOf(color(R.color.tb_green)));
                    include.setMinHeight(dp(48));
                    LinearLayout.LayoutParams choice = new LinearLayout.LayoutParams(MATCH, WRAP);
                    choice.setMargins(dp(12), dp(2), dp(12), dp(2));
                    sources.addView(include, choice);
                    if(on)addItemRow(sources,item);
                    include.setOnClickListener(v->{include.setChecked(on);
                        saveCloud(()->new JSONObject().put("records/draft/include_"+key,!on),this::drawStage);
                    });
                }
                break;
            case 1:
                LinearLayout personal = fieldCard();
                for(TaxCatalog.Item item:groups.get(0).items)
                    if(!item.id.equals("assessment")||"1".equals(TaxData.get(this,"marital")))addItemRow(personal,item);
                break;
            case 2:
                buildSection(groups.get(2));buildSection(groups.get(3));buildSection(groups.get(4));
                buildSection(new TaxCatalog.Section("Advanced reliefs and exemptions",false,TaxCatalog.findItem("b7"),TaxCatalog.findItem("g18"),TaxCatalog.findItem("g21"),TaxCatalog.findItem("g22")));
                break;
            case 3:
                buildSection(new TaxCatalog.Section("Payments and rebates",true,groups.get(5).items.toArray(new TaxCatalog.Item[0])));
                buildSection(groups.get(6));break;
            default:
                Button editIncome = Shell.action(this, "Edit income", () -> move(0));
                styleAction(editIncome, false);
                LinearLayout review = fieldCard();
                review.addView(editIncome);
                for(TaxCatalog.Section group:groups)for(TaxCatalog.Item item:group.items){
                    if(item.id.equals("g16"))continue;
                    if(item.id.equals("assessment")&&!"1".equals(TaxData.get(this,"marital")))continue;
                    if(!cloud.group("draft").optBoolean("include_"+item.id,true))continue;
                    if(!summary(item).equals("Not set"))addItemRow(review,item);
                }
        }
        refreshSummaries();
        if (stage == 0 || stage == 2 || stage == 3) {
            Button help = Shell.action(this, "Help with this stage",
                    () -> startActivity(new Intent(this, GuideActivity.class)));
            styleAction(help, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
            params.topMargin = dp(14);
            sections.addView(help, params);
        }
    }

    private void buildSection(TaxCatalog.Section section) {
        LinearLayout card = fieldCard();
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
        if (body.getChildCount() > 0) body.addView(divider, dLp);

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
        summary.setMaxWidth(dp(132));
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

        if(stage==4){
            java.util.List<String> values=new java.util.ArrayList<>();
            for(TaxCatalog.Field field:item.fields){
                if(!TaxData.applies(this,field.key))continue;
                String value=TaxData.get(this,field);
                if(!value.isEmpty())values.add(field.type==TaxCatalog.AMOUNT||field.type==TaxCatalog.EXPENSE?money(TaxData.num(value)):value);
            }
            return values.isEmpty()?"Not set":android.text.TextUtils.join(" · ",values);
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
        for(TaxCatalog.Section group:TaxCatalog.sections())for(TaxCatalog.Item item:group.items)for(TaxCatalog.Field field:item.fields){
            if(!TaxData.applies(this,field.key))continue;
            String raw=TaxData.get(this,field);
            if(!TaxData.validNumber(raw,field.type!=TaxCatalog.AMOUNT && field.type!=TaxCatalog.EXPENSE)){
                new AlertDialog.Builder(this).setTitle("Review "+item.title).setMessage("A saved value is outside the supported numeric format.")
                        .setPositiveButton("Edit",(d,w)->startActivity(new Intent(this,EntryActivity.class).putExtra(EntryActivity.EXTRA_ITEM,item.id))).show();
                return;
            }
        }
        Map<String, BigDecimal> in = TaxData.toInputs(this);

        boolean confirmedIncome=false;
        for(String k:new String[]{"b1","b2","b3","b4","b5"}) {
            if(cloud.group("inputs").has(k) && cloud.group("draft").optBoolean("include_"+k,true))confirmedIncome=true;
        }
        if(!confirmedIncome){
            new AlertDialog.Builder(this).setMessage("Enter your income before calculating. Enter 0 if applicable.")
                    .setPositiveButton("Income",(d,w)->move(0)).show();return;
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
            if (valid) review.setNeutralButton("Counts are correct", (d, w) -> submitEstimate(in));
            review.show();
            return;
        }
        submitEstimate(in);
    }

    private void submitEstimate(Map<String,BigDecimal> inputs){
        if(inputs.get("joint").intValue()==2){
            new AlertDialog.Builder(this).setTitle("Spouse transfer needs review").setMessage("This route requires both spouses’ transfer figures. Use the YA 2025 Form BE notes before preparing a combined assessment.").setPositiveButton("Review assessment",(d,w)->move(1)).show();
            return;
        }
        TaxCalculator.Result result;
        try{result=TaxCalculator.calculate(inputs);}
        catch(IllegalArgumentException invalid){new AlertDialog.Builder(this).setTitle("Review your inputs").setMessage(invalid.getMessage()).setPositiveButton("Reliefs",(d,w)->move(2)).show();return;}
        if(result.outsideBe){showResult(result);return;}
        java.util.TreeMap<String,BigDecimal> ordered=new java.util.TreeMap<>(inputs);
        String signature=cloud.group("draft").optString("series","initial")+"|"+ordered;
        long id=java.util.UUID.nameUUIDFromBytes(signature.getBytes(java.nio.charset.StandardCharsets.UTF_8)).getMostSignificantBits() & 0x001fffffffffffffL;
        submittedId=id;
        if(cloud.group("history").has("r"+id)){showResult(result);return;}
        long now=System.currentTimeMillis();
        TaxRecord record=TaxRecord.fromResult(id,"YA 2025","YA 2025 estimate",now,result);
        persist(()->{
            JSONObject patch=TaxRecordStore.save(record);
            JSONObject row=patch.getJSONObject("records/history/r"+id);
            row.put("status","completed");JSONObject confirmed=new JSONObject();
            for(Map.Entry<String,BigDecimal> entry:ordered.entrySet())confirmed.put(entry.getKey(),entry.getValue().toPlainString());
            row.put("inputs",confirmed);
            row.put("notification",new JSONObject().put("read",false).put("hidden",false));
            return patch;
        },()->{
            showResult(result);
            if(TaxBuddyApp.settings(this).getBoolean("banners_"+cloud.uid,true)){
                LinearLayout banner=new LinearLayout(this);
                banner.setOrientation(LinearLayout.VERTICAL);banner.setBackgroundResource(R.drawable.bg_card);
                banner.setPadding(dp(12),dp(8),dp(12),dp(8));
                TextView title=new TextView(this);title.setText("✓  Tax calculation completed");title.setTextColor(color(R.color.tb_green));
                title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);banner.addView(title);
                TextView message=new TextView(this);message.setText("Your YA 2025 summary is ready.");banner.addView(message);
                LinearLayout actions=new LinearLayout(this);banner.addView(actions);
                actions.addView(Shell.action(this,"View results",()->Inbox.openRecord(this,id)));
                actions.addView(Shell.action(this,"Dismiss",()->resultContainer.removeView(banner)));
                resultContainer.addView(banner,0);
                if(Shell.motion(this)){banner.setAlpha(0);banner.setTranslationY(dp(6));banner.animate().alpha(1).translationY(0).setDuration(180);}
                banner.postDelayed(()->resultContainer.removeView(banner),8000);
            }
        },id);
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

        final int breakdownStart=resultContainer.getChildCount();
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

        int breakdownEnd=resultContainer.getChildCount();
        android.widget.Button breakdown=Shell.action(this,"Show relief breakdown",()->{});
        for(int i=breakdownStart;i<breakdownEnd;i++)resultContainer.getChildAt(i).setVisibility(View.GONE);
        breakdown.setOnClickListener(v->{
            boolean expand=resultContainer.getChildAt(breakdownStart).getVisibility()!=View.VISIBLE;
            for(int i=breakdownStart;i<breakdownEnd;i++)resultContainer.getChildAt(i).setVisibility(expand?View.VISIBLE:View.GONE);
            breakdown.setText(expand?"Hide relief breakdown":"Show relief breakdown");
        });
        resultContainer.addView(breakdown);
        resultContainer.addView(Shell.action(this,"Open saved result",()->Inbox.openRecord(this,submittedId)));
        resultCard.setVisibility(View.VISIBLE);
        scrollToResult();
    }
    private void scrollToResult() {
        scroll.post(() -> scroll.smoothScrollTo(0, resultCard.getTop() - dp(12)));
    }

    private void resetAll() {
        saveCloud(() -> new JSONObject().put("records/expenses", JSONObject.NULL)
                .put("receipts", JSONObject.NULL).put("records/inputs", JSONObject.NULL).put("records/draft",new JSONObject().put("stage",0).put("series",java.util.UUID.randomUUID().toString())), () -> {
        refreshRecords();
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
