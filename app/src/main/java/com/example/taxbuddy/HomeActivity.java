package com.example.taxbuddy;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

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

    private static final String PREFS_NAME = "tax_prefs";
    private static final String KEY_INCOME = "annual_income";

    private SharedPreferences prefs;
    private TextView tvIncomeValue;
    private DonutChartView chartExpenses;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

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

        // TODO: replace the toasts with startActivity(...) once those screens exist
        findViewById(R.id.cardCalculate).setOnClickListener(v -> toast("Calculate Tax - coming soon"));
        findViewById(R.id.cardHistory).setOnClickListener(v -> toast("History - coming soon"));
        findViewById(R.id.cardProfile).setOnClickListener(v -> toast("Profile - coming soon"));

        loadExpenseChart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadIncome();
    }

    // ---------- Annual income ----------

    private void loadIncome() {
        String saved = prefs.getString(KEY_INCOME, null);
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

        String saved = prefs.getString(KEY_INCOME, null);
        if (saved != null) etIncome.setText(saved);

        // padding around the field
        FrameLayout container = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(etIncome);

        new AlertDialog.Builder(this)
                .setTitle("Annual income (RM)")
                .setMessage("Enter your total income for the year.")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String input = etIncome.getText().toString().trim();
                    try {
                        double value = Double.parseDouble(input);
                        if (value < 0) throw new NumberFormatException();
                        prefs.edit().putString(KEY_INCOME, String.valueOf(value)).apply();
                        loadIncome();
                    } catch (NumberFormatException e) {
                        toast("Please enter a valid amount");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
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

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}