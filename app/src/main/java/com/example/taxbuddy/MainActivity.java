package com.example.taxbuddy;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class MainActivity extends AppCompatActivity {

    View loginCard, signupCard;
    TextView tvGoSignUp, tvGoLogin, tvForgot;
    Button btnSignIn, btnCreate;
    EditText etUsername, etPassword;
    SwitchCompat swRemember;

    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        loginCard = findViewById(R.id.loginCard);
        signupCard = findViewById(R.id.signupCard);
        tvGoSignUp = findViewById(R.id.tvGoSignUp);
        tvGoLogin = findViewById(R.id.tvGoLogin);
        tvForgot = findViewById(R.id.tvForgot);
        btnSignIn = findViewById(R.id.btnSignIn);
        btnCreate = findViewById(R.id.btnCreate);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        swRemember = findViewById(R.id.swRemember);

        prefs = getSharedPreferences("login_prefs", MODE_PRIVATE);

        // load saved username if Remember me was on last time
        if (prefs.getBoolean("remember", false)) {
            etUsername.setText(prefs.getString("username", ""));
            swRemember.setChecked(true);
        }

        // needed so the 3D flip does not look squashed
        float scale = getResources().getDisplayMetrics().density;
        loginCard.setCameraDistance(8000 * scale);
        signupCard.setCameraDistance(8000 * scale);

        // card pops in when the screen opens
        loginCard.setScaleX(0.8f);
        loginCard.setScaleY(0.8f);
        loginCard.setAlpha(0f);
        loginCard.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(500).start();

        tvGoSignUp.setOnClickListener(v -> flipCard(loginCard, signupCard));
        tvGoLogin.setOnClickListener(v -> flipCard(signupCard, loginCard));
        tvForgot.setOnClickListener(v -> showForgotDialog());

        pressEffect(btnSignIn);
        pressEffect(btnCreate);

        btnSignIn.setOnClickListener(v -> signIn());
        btnCreate.setOnClickListener(v ->
                Toast.makeText(this, "Create account clicked", Toast.LENGTH_SHORT).show());
    }

    private void signIn() {
        String user = etUsername.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();

        if (user.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Please fill in username and password", Toast.LENGTH_SHORT).show();
            return;
        }

        // Remember me: save or clear the username
        SharedPreferences.Editor editor = prefs.edit();
        if (swRemember.isChecked()) {
            editor.putBoolean("remember", true);
            editor.putString("username", user);
        } else {
            editor.clear();
        }
        editor.apply();

        Toast.makeText(this, "Welcome, " + user, Toast.LENGTH_SHORT).show();
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }

    // Forgot password: ask for an email in a simple dialog
    private void showForgotDialog() {
        final EditText etEmail = new EditText(this);
        etEmail.setHint("Enter your email");
        etEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);

        new AlertDialog.Builder(this)
                .setTitle("Reset password")
                .setMessage("We will send a reset link to your email.")
                .setView(etEmail)
                .setPositiveButton("Send", (dialog, which) -> {
                    String email = etEmail.getText().toString().trim();
                    if (email.isEmpty()) {
                        Toast.makeText(this, "Email is empty", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Reset link sent to " + email, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // flip: first card turns to the side, then the second card turns in
    private void flipCard(final View front, final View back) {
        front.animate()
                .rotationY(90f)
                .setDuration(250)
                .withEndAction(() -> {
                    front.setVisibility(View.GONE);
                    front.setRotationY(0f);

                    back.setRotationY(-90f);
                    back.setVisibility(View.VISIBLE);
                    back.animate().rotationY(0f).setDuration(250).start();
                })
                .start();
    }

    // button shrinks a bit when pressed
    @SuppressLint("ClickableViewAccessibility")
    private void pressEffect(Button b) {
        b.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start();
            } else if (event.getAction() == MotionEvent.ACTION_UP
                    || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
            return false;
        });
    }
}
