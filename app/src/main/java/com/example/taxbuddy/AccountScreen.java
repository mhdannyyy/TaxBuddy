package com.example.taxbuddy;

import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

abstract class AccountScreen extends AppCompatActivity {
    static final String NOTICE = "account_notice";
    AccountStore accounts;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        accounts = AccountStore.get(this);
    }

    void insetForm() {
        View root = findViewById(R.id.accountRoot);
        View scroll = findViewById(R.id.accountScroll);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, 0);
            scroll.setPadding(0, 0, 0, Math.max(bars.bottom, keyboard));
            return insets;
        });
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(getWindow(), root);
        TypedValue background = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.colorBackground, background, true);
        boolean light = Color.luminance(background.data) > 0.5f;
        controller.setAppearanceLightStatusBars(light);
        controller.setAppearanceLightNavigationBars(light);
        ViewCompat.requestApplyInsets(root);
    }

    static void goToLogin(AppCompatActivity activity, int notice) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (notice != 0) intent.putExtra(NOTICE, notice);
        activity.startActivity(intent);
        activity.finish();
    }

    void message(int text) {
        Snackbar.make(findViewById(R.id.accountRoot), text, Snackbar.LENGTH_LONG).show();
    }

    static void error(TextInputLayout box, int message) {
        box.setError(box.getResources().getString(message));
        if (box.getEditText() != null) box.getEditText().requestFocus();
    }

    static void clearErrorOnEdit(TextInputLayout box) {
        box.getEditText().addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (box.getError() != null) box.setError(null);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }
}
