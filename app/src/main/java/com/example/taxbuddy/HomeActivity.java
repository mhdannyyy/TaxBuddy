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

public class HomeActivity extends AppCompatActivity {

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
    private long accountId;
    private TextView tvIncomeValue;
    private DonutChartView chartExpenses;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Profile/login: only a signed-in account may see the homepage
        accounts = AccountStore.get(this);
        accountId = accounts.session();
        if (accountId == AccountStore.NO_ACCOUNT) {
            AccountScreen.goToLogin(this, 0);
            return;
        }
        setContentView(R.layout.activity_home);

        View root = findViewById(R.id.root);
        tvIncomeValue = findViewById(R.id.tvIncomeValue);
        chartExpenses = findViewById(R.id.chartExpenses);

        // Keep content out from under the status bar / navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // Dark background -> light status/navigation bar icons
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);

        // Tapping the income card opens the Employment income entry page
        findViewById(R.id.cardIncome).setOnClickListener(v -> {
            Intent i = new Intent(this, EntryActivity.class);
            i.putExtra(EntryActivity.EXTRA_ITEM, "b1");
            startActivity(i);
        });

        findViewById(R.id.cardCalculate).setOnClickListener(v ->
                startActivity(new Intent(this, CalculateActivity.class)));
        findViewById(R.id.cardHistory).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
        findViewById(R.id.cardProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        // Refresh every time we come back from the calculator or the profile page
        loadIncome();
        loadExpenseChart();
    }

    // ---------- Annual income (from the calculator's Annual Income items) ----------

    private void loadIncome() {
        BigDecimal total = BigDecimal.ZERO;
        for (String key : INCOME_KEYS) {
            total = total.add(TaxData.num(TaxData.get(this, key)));
        }

        // Nothing entered in the calculator yet: fall back to the income saved on the account
        if (total.signum() == 0) {
            AccountStore.Profile profile = accounts.profile(accountId);
            if (profile != null && profile.income != null) {
                total = TaxData.num(profile.income);
            }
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

        if (data.isEmpty()) {
            chartExpenses.setCenterText("", "");
        } else {
            chartExpenses.setCenterText("Total expenses", money(sum));
        }
        chartExpenses.setData(data, true);
    }

    // ---------- Helpers ----------

    private String money(BigDecimal x) {
        return String.format(Locale.US, "RM %,.2f", x.setScale(2, RoundingMode.HALF_UP));
    }

    private void showMessage(String msg) {
        Snackbar.make(findViewById(R.id.root), msg, Snackbar.LENGTH_LONG).show();
    }
}
