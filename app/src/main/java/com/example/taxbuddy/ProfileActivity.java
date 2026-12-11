package com.example.taxbuddy;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class ProfileActivity extends AccountScreen {
    private String id;
    private TextInputLayout nameBox;
    private EditText name;
    private com.google.firebase.auth.FirebaseUser profile;
    private TextView reminderInfo;
    private View removeReminder;
    private ActivityResultLauncher<String> notificationPermission;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = accounts.session();
        profile = accounts.user(id);
        if (profile == null) {
            accounts.signOut();
            goToLogin(this, 0);
            return;
        }
        setContentView(R.layout.activity_profile);
        Shell.attach(this,4);
        android.widget.LinearLayout settings=(android.widget.LinearLayout)((androidx.core.widget.NestedScrollView)findViewById(R.id.accountScroll)).getChildAt(0);
        settings.addView(Shell.action(this,"Appearance · Light, Dark or System",()->{
            int[] modes={-1,1,2};
            int current=TaxBuddyApp.settings(this).getInt("mode",-1);
            new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Appearance")
                    .setSingleChoiceItems(new String[]{"System default","Light","Dark"},current==-1?0:current,(d,i)->{
                        d.dismiss();TaxBuddyApp.theme(this,modes[i]);
                    }).show();
        }));
        android.widget.CheckBox banners=new android.widget.CheckBox(this);
        banners.setText("Show calculation success banners");
        String preference="banners_"+id;
        banners.setChecked(TaxBuddyApp.settings(this).getBoolean(preference,true));
        banners.setOnCheckedChangeListener((v,on)->TaxBuddyApp.settings(this).edit().putBoolean(preference,on).apply());
        settings.addView(banners);
        settings.addView(Shell.action(this,"Privacy and app details",()->new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("About TaxBuddy").setMessage("Version 1.0 · YA 2025 resident Form BE. Your signed-in account stores drafts, receipts and saved estimates in Firebase. Manage individual records in History. Account deletion removes your cloud records.")
                .setPositiveButton("Tax Guide",(d,w)->startActivity(new android.content.Intent(this,GuideActivity.class))).setNegativeButton("Close",null).show()));
        insetForm();
        ViewCompat.setAccessibilityHeading(findViewById(R.id.screenTitle), true);
        nameBox = findViewById(R.id.nameBox);
        name = nameBox.getEditText();
        String display = profile.getDisplayName();
        if (display == null || display.trim().isEmpty()) display = profile.getEmail();
        name.setText(display);
        updateInitials(display);
        ((TextView) findViewById(R.id.profileEmail)).setText(profile.getEmail());
        clearErrorOnEdit(nameBox);
        findViewById(R.id.goBack).setOnClickListener(v -> finish());
        findViewById(R.id.saveName).setOnClickListener(v -> saveName());
        name.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            saveName();
            return true;
        });
        findViewById(R.id.changePassword).setOnClickListener(v -> showSecurityDialog(false));
        findViewById(R.id.deleteAccount).setOnClickListener(v -> showSecurityDialog(true));
        findViewById(R.id.signOut).setOnClickListener(v -> showSignOutDialog());

        // Tax payment reminder + Form BE deadline
        reminderInfo = findViewById(R.id.reminderInfo);
        removeReminder = findViewById(R.id.removeReminder);
        notificationPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (!granted) snack("Notifications are off. Turn them on in Settings to get your payment reminder.");
                });
        findViewById(R.id.setReminder).setOnClickListener(v -> pickPaymentDate());
        removeReminder.setOnClickListener(v -> {
            PaymentReminder.clear(this, id);
            showReminder();
            snack("Reminder removed");
        });
        showReminder();
        bindDeadline();
    }

    private void showSignOutDialog() {
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setBackground(androidx.core.content.ContextCompat.getDrawable(this, R.drawable.bg_card))
                .setTitle(R.string.signout_question)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sign_out, (prompt, which) -> leave(false))
                .show();
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setAllCaps(false);
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE).setAllCaps(false);
    }

    private void saveName() {
        String value = name.getText().toString().trim();
        if (value.isEmpty()) { error(nameBox, R.string.name_required); return; }
        findViewById(R.id.saveName).setEnabled(false);
        profile.updateProfile(new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                .setDisplayName(value).build()).addOnCompleteListener(this, task -> {
            findViewById(R.id.saveName).setEnabled(true);
            if (!task.isSuccessful()) { message(R.string.try_again); return; }
            updateInitials(value);
            message(R.string.name_saved);
        });
        androidx.core.view.WindowInsetsControllerCompat keyboard = ViewCompat.getWindowInsetsController(name);
        if (keyboard != null) keyboard.hide(androidx.core.view.WindowInsetsCompat.Type.ime());
    }

    private void updateInitials(String fullName) {
        String[] words = fullName.trim().split("\\s+");
        StringBuilder initials = new StringBuilder();
        initials.appendCodePoint(words[0].codePointAt(0));
        if (words.length > 1) initials.appendCodePoint(words[words.length - 1].codePointAt(0));
        ((TextView) findViewById(R.id.initials)).setText(initials.toString().toUpperCase(java.util.Locale.getDefault()));
    }

    private void showSecurityDialog(boolean delete) {
        if (getSupportFragmentManager().findFragmentByTag("security") == null)
            SecurityDialog.create(delete).show(getSupportFragmentManager(), "security");
    }

    private void showReminder() {
        long due = PaymentReminder.get(this, id);
        ((TextView) findViewById(R.id.setReminder)).setText(due == 0L ? "Set payment date and time" : "Change date and time");
        if (due == 0L) {
            reminderInfo.setText("No payment date set. Pick the day and time you plan to pay your tax and we will remind you.");
            removeReminder.setVisibility(View.GONE);
            return;
        }
        boolean is24 = android.text.format.DateFormat.is24HourFormat(this);
        String pattern = is24 ? "d MMM yyyy, HH:mm" : "d MMM yyyy, h:mm a";
        String when = new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(due));
        int days = PaymentReminder.daysUntil(due);
        String left = days <= 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days";
        reminderInfo.setText("Payment reminder: " + when + " (" + left + "). We will notify you then.");
        removeReminder.setVisibility(View.VISIBLE);
    }

    private void pickPaymentDate() {
        Calendar cal = Calendar.getInstance();
        long existing = PaymentReminder.get(this, id);
        boolean hasExisting = existing != 0L && existing > System.currentTimeMillis();
        if (hasExisting) cal.setTimeInMillis(existing);
        // Default time in the clock dialog: the saved time, or 9:00 AM
        final int defHour = hasExisting ? cal.get(Calendar.HOUR_OF_DAY) : 9;
        final int defMinute = hasExisting ? cal.get(Calendar.MINUTE) : 0;

        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> pickPaymentTime(year, month, day, defHour, defMinute),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000); // today or later
        picker.show();
    }

    private void pickPaymentTime(int year, int month, int day, int hour, int minute) {
        TimePickerDialog clock = new TimePickerDialog(this, (view, pickedHour, pickedMinute) -> {
            if (!PaymentReminder.set(this, id, year, month, day, pickedHour, pickedMinute)) {
                snack("That time has already passed. Please pick a time in the future.");
                return;
            }
            showReminder();
            snack("Payment reminder saved");
            askNotificationPermission();
        }, hour, minute, android.text.format.DateFormat.is24HourFormat(this));
        clock.show();
    }

    // ---------- official Form BE deadline ----------

    private void bindDeadline() {
        long due = TaxDeadline.nextEfilingDue();
        String date = new SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(new Date(due));
        int days = PaymentReminder.daysUntil(due);
        int on = 0;
        for (int slot = PaymentReminder.SLOT_14_DAYS; slot <= PaymentReminder.SLOT_CUSTOM_DEADLINE; slot++) {
            if (PaymentReminder.isDeadlineOn(this, id, slot)) on++;
        }
        String summary = "Next: " + date + " (in " + days + " days)";
        if (on > 0) summary += " \u00b7 " + on + (on == 1 ? " reminder on" : " reminders on");
        ((TextView) findViewById(R.id.deadlineSummary)).setText(summary);
        findViewById(R.id.cardDeadline).setOnClickListener(
                v -> startActivity(new Intent(this, DeadlineActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        if (profile != null) bindDeadline(); // refresh after coming back from the deadline page
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void snack(String text) {
        Snackbar.make(findViewById(R.id.accountRoot), text, Snackbar.LENGTH_LONG).show();
    }

    void leave(boolean deleted) {
        if (deleted) PaymentReminder.clearAll(this, id);
        accounts.signOut();
        goToLogin(this, deleted ? R.string.delete_done : R.string.sign_out_done);
    }
}