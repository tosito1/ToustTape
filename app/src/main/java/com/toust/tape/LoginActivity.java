package com.toust.tape;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {
    private SessionManager session;
    private SubsonicClient client;

    private TextInputEditText etServerUrl;
    private TextInputEditText etUsername;
    private TextInputEditText etPassword;
    private TextView tvError;
    private MaterialButton btnLogin;
    private ProgressBar pbLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        session = new SessionManager(this);
        client = new SubsonicClient(session);

        etServerUrl = findViewById(R.id.etServerUrl);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        tvError = findViewById(R.id.tvLoginError);
        btnLogin = findViewById(R.id.btnLogin);
        pbLogin = findViewById(R.id.pbLogin);

        String savedUrl = session.getServerUrl();
        etServerUrl.setText(savedUrl.isEmpty() ? BuildConfig.NAVIDROME_URL : savedUrl);
        etUsername.setText(session.getUsername());

        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        String url = etServerUrl.getText() != null ? etServerUrl.getText().toString().trim() : "";
        String user = etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
        String pass = etPassword.getText() != null ? etPassword.getText().toString() : "";

        if (url.isEmpty() || user.isEmpty() || pass.isEmpty()) {
            showError("Completa servidor, usuario y contraseña.");
            return;
        }

        tvError.setVisibility(View.GONE);
        pbLogin.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        client.testLogin(url, user, pass, new SubsonicClient.Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                session.saveSession(url, user, pass);
                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                finish();
            }

            @Override
            public void onError(String message) {
                pbLogin.setVisibility(View.GONE);
                btnLogin.setEnabled(true);
                showError("Error: " + message);
            }
        });
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }
}
