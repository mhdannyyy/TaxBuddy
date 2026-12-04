package com.example.taxbuddy;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

public class MainActivity extends AccountScreen {
    private boolean creating, flipping;
    private TextInputLayout nameBox, emailBox, passwordBox;
    private EditText name, email, password;
    private CheckBox remember;
    private MaterialButton submit, changeMode;
    private SenCoinView coin;
    private View forgot;
    private AccountWork work;
    private SharedPreferences prefs;
    private OnBackPressedCallback signupBack;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (accounts.session() != AccountStore.NO_ACCOUNT) {
            openHome();
            return;
        }
        setContentView(R.layout.activity_main);
        insetForm();
        prefs = getSharedPreferences("login_prefs", MODE_PRIVATE);
        work = new ViewModelProvider(this).get(AccountWork.class);
        nameBox = findViewById(R.id.nameBox);
        emailBox = findViewById(R.id.emailBox);
        passwordBox = findViewById(R.id.passwordBox);
        name = nameBox.getEditText();
        email = emailBox.getEditText();
        password = passwordBox.getEditText();
        remember = findViewById(R.id.swRemember);
        submit = findViewById(R.id.submit);
        changeMode = findViewById(R.id.changeMode);
        coin = findViewById(R.id.coin);
        forgot = findViewById(R.id.tvForgot);
        signupBack = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { switchForm(); }
        };
        getOnBackPressedDispatcher().addCallback(this, signupBack);
        clearErrorOnEdit(nameBox);
        clearErrorOnEdit(emailBox);
        clearErrorOnEdit(passwordBox);
        if (state == null && prefs.getBoolean("remember", false)) {
            String savedEmail = prefs.getString("username", "");
            if (Patterns.EMAIL_ADDRESS.matcher(savedEmail).matches()) {
                email.setText(savedEmail);
                remember.setChecked(true);
            }
        }
        creating = state != null && state.getBoolean("creating");
        renderMode();
        submit.setOnClickListener(v -> submitForm());
        changeMode.setOnClickListener(v -> switchForm());
        forgot.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.password_help).setMessage(R.string.help_text)
                .setPositiveButton(R.string.ok, null).show());
        password.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            submitForm();
            return true;
        });
        work.result.observe(this, value -> {
            if (value == null) return;
            work.consume();
            setBusy(false);
            if (value == AccountWork.DUPLICATE) error(emailBox, R.string.email_taken);
            else if (value == AccountWork.FAILURE) message(R.string.try_again);
            else if (value == AccountStore.NO_ACCOUNT) error(passwordBox, R.string.incorrect_login);
            else {
                if (!creating) {
                    SharedPreferences.Editor editor = prefs.edit().putBoolean("remember", remember.isChecked());
                    if (remember.isChecked()) editor.putString("username", email.getText().toString().trim());
                    else editor.remove("username");
                    editor.apply();
                }
                accounts.openSession(value);
                openHome();
            }
        });
        setBusy(work.busy);
        int notice = getIntent().getIntExtra(NOTICE, 0);
        if (state == null && (notice == R.string.sign_out_done || notice == R.string.delete_done))
            coin.post(() -> message(notice));
    }

    private void openHome() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }

    private void renderMode() {
        ((TextView) findViewById(R.id.screenTitle)).setText(creating ? R.string.signup_heading : R.string.login_heading);
        ((TextView) findViewById(R.id.screenSubtitle)).setText(creating ? R.string.create_subtitle : R.string.login_subtitle);
        ViewCompat.setAccessibilityHeading(findViewById(R.id.screenTitle), true);
        submit.setText(creating ? R.string.create_account : R.string.sign_in);
        changeMode.setText(creating ? R.string.switch_to_login : R.string.switch_to_signup);
        coin.setReverse(creating);
        changeMode.setContentDescription(getString(creating ? R.string.flip_login : R.string.flip_join));
        findViewById(R.id.faceScroll).scrollTo(0, 0);
        nameBox.setVisibility(creating ? View.VISIBLE : View.GONE);
        forgot.setVisibility(creating ? View.GONE : View.VISIBLE);
        remember.setVisibility(creating ? View.GONE : View.VISIBLE);
        passwordBox.setHint(creating ? R.string.signup_password : R.string.password);
        if (Build.VERSION.SDK_INT >= 26) password.setAutofillHints(creating ? "newPassword" : "password");
        signupBack.setEnabled(creating);
    }

    private void switchForm() {
        if (work.busy || flipping) return;
        androidx.core.view.WindowInsetsControllerCompat keyboard = ViewCompat.getWindowInsetsController(coin);
        if (keyboard != null) keyboard.hide(WindowInsetsCompat.Type.ime());
        password.setText("");
        password.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        nameBox.setError(null);
        emailBox.setError(null);
        passwordBox.setError(null);
        findViewById(R.id.faceContents).requestFocus();
        creating = !creating;
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
            renderMode();
            return;
        }
        flipping = true;
        float distance = getResources().getDisplayMetrics().density * 8000;
        coin.setCameraDistance(distance);
        coin.animate().rotationY(90f).setDuration(230).withEndAction(() -> {
            renderMode();
            coin.setRotationY(-90f);
            coin.animate().rotationY(0f).setDuration(230)
                    .withEndAction(() -> flipping = false).start();
        }).start();
    }

    private void submitForm() {
        if (work.busy || flipping) return;
        String fullName = name.getText().toString().trim();
        String address = email.getText().toString().trim();
        String secret = password.getText().toString();
        if (creating && fullName.isEmpty()) { error(nameBox, R.string.name_required); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) { error(emailBox, R.string.email_required); return; }
        if (secret.isEmpty()) { error(passwordBox, R.string.password_required); return; }
        if (creating && secret.length() < 8) { error(passwordBox, R.string.password_hint); return; }
        boolean signup = creating;
        AccountStore store = accounts;
        setBusy(true);
        work.start(() -> signup ? store.register(address, fullName, secret) : store.authenticate(address, secret));
    }

    private void setBusy(boolean busy) {
        submit.setEnabled(!busy);
        changeMode.setEnabled(!busy);
        emailBox.setEnabled(!busy);
        passwordBox.setEnabled(!busy);
        nameBox.setEnabled(!busy);
        remember.setEnabled(!busy);
        submit.setText(busy ? (creating ? R.string.status_create : R.string.status_email_password)
                : (creating ? R.string.create_account : R.string.sign_in));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("creating", creating);
    }
}
