package com.example.taxbuddy;

import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

public class ProfileActivity extends AccountScreen {
    private String id;
    private TextInputLayout nameBox;
    private EditText name;
    private com.google.firebase.auth.FirebaseUser profile;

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

    void leave(boolean deleted) {
        accounts.signOut();
        goToLogin(this, deleted ? R.string.delete_done : R.string.sign_out_done);
    }
}
