package app.griscal.notif;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import app.griscal.notif.databinding.ActivityLoginBinding;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Edge-to-edge is enforced on targetSdk 35+; handle insets ourselves so the
        // title/fields/button aren't drawn behind the status bar, nav bar, or keyboard.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeUtils.applyInsets(binding.getRoot(), true, true);

        auth = FirebaseAuth.getInstance();

        // Already logged in — go straight to main
        FirebaseUser current = auth.getCurrentUser();
        if (current != null) {
            goToMain();
            return;
        }

        binding.btnLogin.setOnClickListener(v -> login());
    }

    private void login() {
        String email = binding.etEmail.getText().toString().trim();
        String pass  = binding.etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(pass)) {
            Toast.makeText(this, "Enter email and password", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnLogin.setEnabled(false);
        binding.progressBar.setVisibility(View.VISIBLE);

        auth.signInWithEmailAndPassword(email, pass)
            .addOnSuccessListener(result -> goToMain())
            .addOnFailureListener(e -> {
                binding.btnLogin.setEnabled(true);
                binding.progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "Login failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
    }

    private void goToMain() {
        // Schedule local Android notifications in the background
        ReminderSyncService.start(this);

        // Get a fresh ID token and pass it to the WebView so the web app auto-signs in too
        auth.getCurrentUser().getIdToken(false)
            .addOnSuccessListener(result -> {
                Intent intent = new Intent(this, WebAppActivity.class);
                intent.putExtra(WebAppActivity.EXTRA_ID_TOKEN, result.getToken());
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                startActivity(new Intent(this, WebAppActivity.class));
                finish();
            });
    }
}
