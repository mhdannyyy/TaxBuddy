package com.example.taxbuddy;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.google.android.material.snackbar.Snackbar;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends AppCompatActivity {

    private AccountStore accounts;
    private long accountId;
    private TextView tvIncomeValue;
    private DonutChartView chartExpenses;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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

        // Click listeners
        findViewById(R.id.cardIncome).setOnClickListener(v -> showIncomeDialog());

        findViewById(R.id.cardCalculate).setOnClickListener(v -> showMessage("Calculate Tax - coming soon"));
        findViewById(R.id.cardHistory).setOnClickListener(v -> showMessage("History - coming soon"));
        findViewById(R.id.cardProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));

        loadExpenseChart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing()) loadIncome();
    }

    // ---------- Annual income ----------

    private void loadIncome() {
        AccountStore.Profile profile = accounts.profile(accountId);
        String saved = profile == null ? null : profile.income;
        if (saved == null) {
            tvIncomeValue.setText("Tap to set your income");
            return;
        }
        try {
            double income = Double.parseDouble(saved);
            tvIncomeValue.setText(String.format(Locale.US, "RM %,.2f", income));
        } catch (NumberFormatException e) {
            tvIncomeValue.setText("Tap to set your income");
        }
    }

    private void showIncomeDialog() {
        final EditText etIncome = new EditText(this);
        etIncome.setHint("e.g. 60000");
        etIncome.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        AccountStore.Profile profile = accounts.profile(accountId);
        String saved = profile == null ? null : profile.income;
        if (saved != null) etIncome.setText(saved);

        // padding around the field
        FrameLayout container = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(etIncome);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Annual income (RM)")
                .setMessage("Enter your total income for the year.")
                .setView(container)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String input = etIncome.getText().toString().trim();
                    try {
                        double value = Double.parseDouble(input);
                        if (!Double.isFinite(value) || value < 0) throw new NumberFormatException();
                        if (!accounts.setIncome(accountId, input)) {
                            etIncome.setError(getString(R.string.try_again));
                            return;
                        }
                        loadIncome();
                        dialog.dismiss();
                    } catch (NumberFormatException e) {
                        etIncome.setError(getString(R.string.income_invalid));
                    }
                }));
        dialog.show();
    }

    // ---------- Expenses chart ----------

    private void loadExpenseChart() {
        // Later: build this list from the saved expense records (Firebase) grouped by sector.
        List<DonutChartView.Slice> data = new ArrayList<>();
        data.add(new DonutChartView.Slice("Shopping", 1440f, color(R.color.chart_shopping)));
        data.add(new DonutChartView.Slice("Education", 1010f, color(R.color.chart_education)));
        data.add(new DonutChartView.Slice("Technology", 560f, color(R.color.chart_technology)));
        data.add(new DonutChartView.Slice("Medical", 470f, color(R.color.chart_medical)));

        float total = 0f;
        for (DonutChartView.Slice s : data) total += s.value;

        chartExpenses.setCenterText("Total expenses", String.format(Locale.US, "RM %,.0f", total));
        chartExpenses.setData(data, true);
    }

    // ---------- Helpers ----------

    private int color(int resId) {
        return androidx.core.content.ContextCompat.getColor(this, resId);
    }

    private void showMessage(String msg) {
        Snackbar.make(findViewById(R.id.root), msg, Snackbar.LENGTH_LONG).show();
    }
}
