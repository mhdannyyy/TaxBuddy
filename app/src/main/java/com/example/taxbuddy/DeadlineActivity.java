package com.example.taxbuddy;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Explains the yearly Form BE deadline and lets the user switch on reminders for it. */
public class DeadlineActivity extends AppCompatActivity {

    private String accountId;
    private ActivityResultLauncher<String> notificationPermission;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        accountId = AccountStore.get(this).session();
        if (accountId == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_deadline);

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

        notificationPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (!granted) snack("Notifications are off. Turn them on in Settings to get reminders.");
                });

        findViewById(R.id.goBack).setOnClickListener(v -> finish());

        long due = TaxDeadline.nextEfilingDue();
        String date = new SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(new Date(due));
        int days = PaymentReminder.daysUntil(due);
        ((TextView) findViewById(R.id.tvNextDate)).setText(date);
        ((TextView) findViewById(R.id.tvCountdown)).setText(days == 1 ? "1 day to go" : days + " days to go");

        bindSwitch(R.id.switchDl14, PaymentReminder.SLOT_14_DAYS);
        bindSwitch(R.id.switchDl3, PaymentReminder.SLOT_3_DAYS);
        bindSwitch(R.id.switchDlDue, PaymentReminder.SLOT_DUE_DATE);
        bindSwitch(R.id.switchDlCustom, PaymentReminder.SLOT_CUSTOM_DEADLINE);

        showCustomDays();
        findViewById(R.id.tvCustomDays).setOnClickListener(v -> askCustomDays());
    }

    private void showCustomDays() {
        int days = PaymentReminder.customDays(this, accountId);
        ((TextView) findViewById(R.id.tvCustomDays)).setText(
                "Custom reminder: " + days + (days == 1 ? " day" : " days") + " before \u00b7 tap to change");
    }

    private void askCustomDays() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("Number of days (1 to 300)");
        input.setText(String.valueOf(PaymentReminder.customDays(this, accountId)));
        input.setSelection(input.getText().length());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remind me how many days before?")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    int days;
                    try {
                        days = Integer.parseInt(input.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        days = 0;
                    }
                    if (days < 1 || days > 300) {
                        snack("Please enter a number from 1 to 300.");
                        return;
                    }
                    if (!PaymentReminder.setCustomDays(this, accountId, days)) {
                        snack("That many days before has already passed this year. Try fewer days.");
                        return;
                    }
                    showCustomDays();
                    snack("Saved");
                })
                .show();
    }

    private void bindSwitch(int viewId, int slot) {
        SwitchMaterial toggle = findViewById(viewId);
        toggle.setChecked(PaymentReminder.isDeadlineOn(this, accountId, slot));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (!PaymentReminder.setDeadline(this, accountId, slot, checked)) {
                button.setChecked(false);
                snack("That reminder time has already passed for this year.");
                return;
            }
            if (checked) askNotificationPermission();
        });
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void snack(String text) {
        Snackbar.make(findViewById(R.id.root), text, Snackbar.LENGTH_LONG).show();
    }
}