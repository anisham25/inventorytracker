package com.example.creset;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.creset.ui.ScreenSetup;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth auth;

    private TextInputLayout emailLayout, passwordLayout;
    private TextInputEditText emailInput, passwordInput;
    private TextView errorText;
    private MaterialButton btnSignIn;
    private View progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ScreenSetup.edgeToEdge(this);
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            goToDashboard();
            return;
        }

        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        emailLayout = findViewById(R.id.email_layout);
        passwordLayout = findViewById(R.id.password_layout);
        emailInput = findViewById(R.id.email_input);
        passwordInput = findViewById(R.id.password_input);
        errorText = findViewById(R.id.error_text);
        btnSignIn = findViewById(R.id.btn_submit);
        progress = findViewById(R.id.progress);

        btnSignIn.setOnClickListener(v -> signIn());
        findViewById(R.id.btn_forgot).setOnClickListener(v -> sendPasswordReset());
    }

    private void signIn() {
        clearErrors();
        String email = text(emailInput);
        String password = text(passwordInput);
        if (!validEmail(email)) return;
        if (password.isEmpty()) {
            passwordLayout.setError("Enter your password");
            return;
        }

        setBusy(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> goToDashboard())
                .addOnFailureListener(e -> {
                    setBusy(false);
                    showError(e.getMessage());
                });
    }

    private void sendPasswordReset() {
        clearErrors();
        String email = text(emailInput);
        if (!validEmail(email)) return;
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(v -> Toast.makeText(this,
                        "Password reset email sent to " + email, Toast.LENGTH_LONG).show())
                .addOnFailureListener(e -> showError(e.getMessage()));
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private boolean validEmail(String email) {
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.setError("Enter a valid email address");
            return false;
        }
        return true;
    }

    private void setBusy(boolean busy) {
        btnSignIn.setEnabled(!busy);
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        errorText.setText(message == null ? "Something went wrong. Please try again." : message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void clearErrors() {
        emailLayout.setError(null);
        passwordLayout.setError(null);
        errorText.setVisibility(View.GONE);
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
