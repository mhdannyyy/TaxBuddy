package com.example.taxbuddy;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

public class ProfileActivity extends AccountScreen {
    private long id;
    private TextInputLayout nameBox;
    private EditText name;
    private AccountStore.Profile profile;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = accounts.session();
        profile = accounts.profile(id);
        if (profile == null) {
            accounts.signOut();
            goToLogin(this, 0);
            return;
        }
        setContentView(R.layout.activity_profile);
        insetForm();
        ViewCompat.setAccessibilityHeading(findViewById(R.id.screenTitle), true);
        nameBox = findViewById(R.id.nameBox);
        name = nameBox.getEditText();
        name.setText(profile.name);
        updateInitials(profile.name);
        ((TextView) findViewById(R.id.profileEmail)).setText(profile.email);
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
        if (!accounts.rename(id, value)) { message(R.string.try_again); return; }
        name.setText(value);
        updateInitials(value);
        androidx.core.view.WindowInsetsControllerCompat keyboard = ViewCompat.getWindowInsetsController(name);
        if (keyboard != null) keyboard.hide(androidx.core.view.WindowInsetsCompat.Type.ime());
        message(R.string.name_saved);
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

    void leave(boolean deleted) {
        if (deleted) {
            TaxData.clearAll(this);
            ExpenseStore.clearAll(this);
            SharedPreferences prefs = getSharedPreferences("login_prefs", MODE_PRIVATE);
            if (profile.email.equalsIgnoreCase(prefs.getString("username", "")))
                prefs.edit().remove("username").remove("remember").apply();
        }
        accounts.signOut();
        goToLogin(this, deleted ? R.string.delete_done : R.string.sign_out_done);
    }
}
