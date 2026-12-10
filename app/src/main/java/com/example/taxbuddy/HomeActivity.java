package com.example.taxbuddy;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.snackbar.Snackbar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends CloudActivity {

    // Chart sectors and the calculator fields that feed each one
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

    // Income fields shown in "Saved annual income"
    private static final String[] INCOME_KEYS = {"b1", "b2", "b3", "b4", "b5"};

    private AccountStore accounts;
    private String accountId;
    private TextView tvIncomeValue;
    private DonutChartView chartExpenses;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    private android.widget.Button bell, latest, resume, newDraft;
    @Override protected void showRecords() {

        // Profile/login: only a signed-in account may see the homepage
        accounts = AccountStore.get(this);
        accountId = accounts.session();
        if (accountId == null) {
            AccountScreen.goToLogin(this, 0);
            return;
        }
        setContentView(R.layout.activity_home);
        Shell.attach(this,0);

        View root = findViewById(R.id.root);
        tvIncomeValue = findViewById(R.id.tvIncomeValue);
        chartExpenses = findViewById(R.id.chartExpenses);

        android.view.View income = findViewById(R.id.cardIncome);
        android.widget.LinearLayout body=(android.widget.LinearLayout)income.getParent();
        int pos=body.indexOfChild(income);
        String display=com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getDisplayName();
        android.widget.TextView welcome=new android.widget.TextView(this);
        welcome.setText((display==null?"Welcome":"Welcome, "+display)+" · YA 2025");welcome.setTextSize(20);
        body.addView(welcome,pos++);
        bell=Shell.action(this,"Notifications",()->Inbox.show(this,bell,this::refreshRecords));
        bell.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_bell_nav,0,0,0);
        android.widget.LinearLayout header=findViewById(R.id.dashboardHeader);
        android.widget.Space spacer=new android.widget.Space(this);
        header.addView(spacer,new android.widget.LinearLayout.LayoutParams(0,1,1));
        header.addView(bell);
        bell.setBackground(Shell.surface(this,R.color.tb_card,18));
        bell.setMinWidth(Shell.dp(this,48));
        bell.setMinimumWidth(Shell.dp(this,48));
        bell.setTextColor(getColor(R.color.tb_text_primary));
        resume=Shell.action(this,"Start tax calculation",()->startActivity(new Intent(this,CalculateActivity.class)));
        resume.setBackground(Shell.surface(this,R.color.tb_action,16));
        resume.setTextColor(getColor(R.color.tb_on_action));
        body.addView(resume,pos++);
        newDraft=Shell.action(this,"Start a new draft",()->{
            Runnable start=()->saveCloud(()->new org.json.JSONObject().put("records/draft",new org.json.JSONObject().put("series",java.util.UUID.randomUUID().toString()).put("stage",0))
                    .put("records/inputs",org.json.JSONObject.NULL).put("records/expenses",org.json.JSONObject.NULL).put("receipts",org.json.JSONObject.NULL),
                    ()->startActivity(new Intent(this,CalculateActivity.class)));
            new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Start a new draft?")
                    .setMessage("Clear current inputs, expense entries and their receipts? Completed estimates stay in History.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Start new draft",(d,w)->start.run()).show();
        });body.addView(newDraft,pos++);
        latest=Shell.action(this,"No completed estimate yet",()->{
            java.util.List<TaxRecord> rows=TaxRecordStore.listAll(this);
            if(!rows.isEmpty())Inbox.openRecord(this,rows.get(0).id);
        });
        latest.setBackground(Shell.surface(this,R.color.tb_card,16));
        latest.setTextColor(getColor(R.color.tb_text_secondary));
        android.widget.LinearLayout.LayoutParams latestParams=new android.widget.LinearLayout.LayoutParams(-1,-2);
        latestParams.topMargin=Shell.dp(this,8);
        body.addView(latest,pos,latestParams);
        // Keep content out from under the status bar / navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // Dark background -> light status/navigation bar icons
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        controller.setAppearanceLightStatusBars(Shell.light(this));
        controller.setAppearanceLightNavigationBars(Shell.light(this));

        // Tapping the income card opens the Employment income entry page
        findViewById(R.id.cardIncome).setOnClickListener(v -> {
            Intent i = new Intent(this, EntryActivity.class);
            i.putExtra(EntryActivity.EXTRA_ITEM, "b1");
            startActivity(i);
        });


    }

    @Override
    protected void refreshRecords() {
        if (isFinishing()) return;
        // Refresh every time we come back from the calculator or the profile page
        int unread=Inbox.unread(this);
        bell.setText(unread==0?"":String.valueOf(unread));
        bell.setContentDescription("Notifications · "+unread+" unread");
        newDraft.setVisibility(cloud.group("inputs").length()+cloud.group("expenses").length()>0?View.VISIBLE:View.GONE);
        resume.setText(cloud.group("inputs").length()+cloud.group("expenses").length()>0?"Resume tax calculation":"Start tax calculation");
        java.util.List<TaxRecord> rows=TaxRecordStore.listAll(this);
        latest.setEnabled(!rows.isEmpty());
        if(!rows.isEmpty()){
            TaxRecord r=rows.get(0);
            latest.setText("Latest estimate · "+money(r.b28.abs())+(r.b28.signum()<0?" paid in excess":" outstanding"));
        }else latest.setText("No completed estimate yet");
        loadIncome();
        loadExpenseChart();
    }

    // ---------- Annual income (from the calculator's Annual Income items) ----------

    private void loadIncome() {
        BigDecimal total = BigDecimal.ZERO;
        for (String key : INCOME_KEYS) {
            if(cloud.group("draft").optBoolean("include_"+key,true))total = total.add(TaxData.num(TaxData.get(this, key)));
        }

        if (total.signum() == 0) {
            tvIncomeValue.setText("Tap to set your income");
        } else {
            tvIncomeValue.setText(money(total));
        }
    }

    // ---------- Expenses chart (from saved expense records) ----------

    private void loadExpenseChart() {
        List<DonutChartView.Slice> data = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;

        for (int i = 0; i < SECTOR_NAMES.length; i++) {
            BigDecimal sector = BigDecimal.ZERO;
            for (String key : SECTOR_KEYS[i]) {
                sector = sector.add(ExpenseStore.total(this, key));
            }
            if (sector.signum() > 0) {
                data.add(new DonutChartView.Slice(SECTOR_NAMES[i], sector.floatValue(),
                        ContextCompat.getColor(this, SECTOR_COLORS[i])));
                sum = sum.add(sector);
            }
        }

        chartExpenses.setVisibility(data.isEmpty()?View.GONE:View.VISIBLE);
        findViewById(R.id.emptyExpenses).setVisibility(data.isEmpty()?View.VISIBLE:View.GONE);
        if (data.isEmpty()) {
            chartExpenses.setCenterText("", "");
        } else {
            chartExpenses.setCenterText("Total expenses", money(sum));
        }
        chartExpenses.setData(data, Shell.motion(this));
    }

    // ---------- Helpers ----------

    private String money(BigDecimal x) {
        return String.format(Locale.US, "RM %,.2f", x.setScale(2, RoundingMode.HALF_UP));
    }

    private void showMessage(String msg) {
        Snackbar.make(findViewById(R.id.root), msg, Snackbar.LENGTH_LONG).show();
    }
}
