package com.nexora.obby;

import androidx.fragment.app.FragmentActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AccountActivity extends FragmentActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText serverField, loginField, emailField, passwordField;
    private CheckBox registerMode, biometricMode;
    private TextView status;
    private Button submit;
    private ProgressBar progress;
    private boolean busy = false;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff101a32);
        getWindow().setNavigationBarColor(0xff101a32);
        buildUi();
        String savedServer = getSharedPreferences("nexora_account", MODE_PRIVATE).getString("api_base", "");
        serverField.setText(savedServer);
        String token = SecureSessionStore.read(this);
        if (!token.isEmpty() && !savedServer.isEmpty()) {
            if (getSharedPreferences("nexora_account", MODE_PRIVATE).getBoolean("biometric_enabled", false)) authenticateSavedSession(savedServer, token);
            else validateSavedSession(savedServer, token);
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff101a32);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(24), dp(26), dp(28));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(root);

        TextView logo = label("NEXORA", 38, 0xffffffff, true);
        logo.setGravity(Gravity.CENTER);
        root.addView(logo, matchWrap());
        TextView subtitle = label("Tu cuenta. Tus juegos. Tu progreso.", 15, 0xff8cf5df, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sub = matchWrap(); sub.topMargin=dp(7); sub.bottomMargin=dp(24);
        root.addView(subtitle, sub);

        TextView accountTitle = label("INICIAR SESIÓN", 21, 0xffffffff, true);
        root.addView(accountTitle, matchWrap());

        serverField = field("Servidor API HTTPS (URL base)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        serverField.setSingleLine(true);
        serverField.setText("".trim());
        root.addView(serverField, fieldParams());

        loginField = field("Usuario o correo electrónico", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        loginField.setSingleLine(true);
        root.addView(loginField, fieldParams());

        emailField = field("Correo electrónico (para registrarte)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailField.setSingleLine(true);
        emailField.setVisibility(View.GONE);
        root.addView(emailField, fieldParams());

        passwordField = field("Contraseña (mínimo 12 caracteres)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordField.setSingleLine(true);
        root.addView(passwordField, fieldParams());

        registerMode = new CheckBox(this);
        registerMode.setText("Crear una cuenta nueva");
        registerMode.setTextColor(0xffd8e6f5);
        registerMode.setButtonTintList(android.content.res.ColorStateList.valueOf(0xff8cf5df));
        LinearLayout.LayoutParams check = matchWrap(); check.topMargin=dp(6);
        root.addView(registerMode, check);
        registerMode.setOnCheckedChangeListener((v, checked) -> {
            emailField.setVisibility(checked ? View.VISIBLE : View.GONE);
            biometricMode.setVisibility(checked ? View.GONE : View.VISIBLE);
            accountTitle.setText(checked ? "CREAR CUENTA" : "INICIAR SESIÓN");
            submit.setText(checked ? "REGISTRARME" : "ENTRAR");
        });

        biometricMode = new CheckBox(this);
        biometricMode.setText("Pedir huella o biometría al abrir Nexora");
        biometricMode.setTextColor(0xffd8e6f5);
        biometricMode.setButtonTintList(android.content.res.ColorStateList.valueOf(0xff8cf5df));
        biometricMode.setChecked(getSharedPreferences("nexora_account", MODE_PRIVATE).getBoolean("biometric_enabled", false));
        LinearLayout.LayoutParams bioParams = matchWrap(); bioParams.topMargin = dp(10);
        root.addView(biometricMode, bioParams);

        submit = new Button(this);
        submit.setText("ENTRAR");
        submit.setTextColor(0xffffffff);
        submit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff287d83));
        LinearLayout.LayoutParams bp = matchWrap(); bp.topMargin=dp(20); bp.height=dp(54);
        root.addView(submit, bp);
        submit.setOnClickListener(v -> submitAuth());

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(42),dp(42)); pp.topMargin=dp(12);
        root.addView(progress, pp);

        status = label("Conecta con el servidor oficial de Nexora para continuar.", 13, 0xffb8c9dc, false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = matchWrap(); sp.topMargin=dp(16);
        root.addView(status, sp);

        TextView note = label("Tu sesión se guardará cifrada en este dispositivo. Nexora nunca almacena tu contraseña en el teléfono.", 12, 0xff8198b3, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = matchWrap(); np.topMargin=dp(24);
        root.addView(note, np);

        setContentView(scroll);
    }

    private void submitAuth() {
        if (busy) return;
        String base = normalizeBase(serverField.getText().toString());
        String login = loginField.getText().toString().trim();
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        boolean registering = registerMode.isChecked();
        if (base == null) { message("Introduce una URL HTTPS válida para el servidor Nexora."); return; }
        if (login.isEmpty() || password.isEmpty()) { message("Completa usuario y contraseña."); return; }
        if (registering && (email.isEmpty() || password.length() < 12)) { message("El registro requiere correo y contraseña de al menos 12 caracteres."); return; }
        if (biometricMode.isChecked() && BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
            message("Configura huella, rostro o bloqueo de pantalla compatible antes de activar esta opción.");
            return;
        }
        getSharedPreferences("nexora_account", MODE_PRIVATE).edit()
                .putString("api_base", base)
                .putBoolean("biometric_enabled", biometricMode.isChecked())
                .apply();
        JSONObject body = new JSONObject();
        try {
            if (registering) {
                body.put("username", login);
                body.put("email", email);
                body.put("password", password);
            } else {
                body.put("login", login);
                body.put("password", password);
            }
        } catch (Exception e) { message("No se pudo preparar la solicitud."); return; }
        setBusy(true, "Conectando con Nexora…");
        io.execute(() -> {
            try {
                JSONObject response = request(base + (registering ? "/api/v1/auth/register" : "/api/v1/auth/login"), "POST", body, null);
                String token = response.optString("access_token", "");
                if (token.isEmpty()) throw new Exception("El servidor no devolvió una sesión válida.");
                SecureSessionStore.write(this, token);
                JSONObject me = request(base + "/api/v1/me", "GET", null, token);
                String username = me.getJSONObject("user").optString("username", login);
                String role = me.getJSONObject("user").optString("role", "player");
                getSharedPreferences("nexora_account", MODE_PRIVATE).edit()
                        .putString("account_username", username)
                        .putString("account_role", role)
                        .apply();
                main.post(() -> {
                    setBusy(false, "Sesión iniciada como " + username + ".");
                    openGame();
                });
            } catch (Exception e) {
                SecureSessionStore.clear(this);
                String error = e.getMessage() == null ? "No se pudo conectar." : e.getMessage();
                main.post(() -> setBusy(false, error));
            }
        });
    }

    private void authenticateSavedSession(String base, String token) {
        int capability = BiometricManager.from(this).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        if (capability != BiometricManager.BIOMETRIC_SUCCESS) {
            setBusy(false, "La biometría no está disponible. Desactívala o configura el bloqueo del dispositivo.");
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        validateSavedSession(base, token);
                    }
                    @Override public void onAuthenticationError(int code, CharSequence message) {
                        setBusy(false, "Desbloqueo cancelado. Usa la contraseña para iniciar sesión.");
                    }
                    @Override public void onAuthenticationFailed() {
                        setBusy(false, "No se reconoció la biometría. Inténtalo otra vez.");
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Desbloquear Nexora")
                .setSubtitle("Confirma tu identidad para usar la sesión guardada")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        prompt.authenticate(info);
    }

    private void validateSavedSession(String base, String token) {
        setBusy(true, "Comprobando tu sesión guardada…");
        io.execute(() -> {
            try {
                JSONObject me = request(base + "/api/v1/me", "GET", null, token);
                String username = me.getJSONObject("user").optString("username", "jugador");
                String role = me.getJSONObject("user").optString("role", "player");
                getSharedPreferences("nexora_account", MODE_PRIVATE).edit()
                        .putString("account_username", username)
                        .putString("account_role", role)
                        .apply();
                main.post(() -> { setBusy(false, "Bienvenido, " + username + "."); openGame(); });
            } catch (Exception e) {
                boolean expired = e instanceof ApiException && ((ApiException)e).statusCode == 401;
                if (expired) SecureSessionStore.clear(this);
                String message = expired
                        ? "Tu sesión expiró. Inicia sesión otra vez."
                        : "No se pudo verificar la sesión. Comprueba tu conexión; no hemos borrado tu sesión.";
                main.post(() -> setBusy(false, message));
            }
        });
    }

    private static final class ApiException extends Exception {
        final int statusCode;
        ApiException(int statusCode, String message) { super(message); this.statusCode = statusCode; }
    }

    private JSONObject request(String address, String method, JSONObject body, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(12000);
        connection.setRequestProperty("Accept", "application/json");
        if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder result = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line; while ((line = reader.readLine()) != null) result.append(line);
            }
        }
        connection.disconnect();
        JSONObject json = result.length() == 0 ? new JSONObject() : new JSONObject(result.toString());
        if (code < 200 || code >= 300) {
            JSONObject err = json.optJSONObject("error");
            throw new ApiException(code, err == null ? "Error HTTP " + code : err.optString("message", "Error HTTP " + code));
        }
        return json;
    }

    private String normalizeBase(String value) {
        String s = value.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length()-1);
        if (!s.startsWith("https://") || s.length() < 12 || s.contains(" ")) return null;
        return s;
    }

    private void setBusy(boolean value, String text) {
        busy = value;
        if (submit != null) submit.setEnabled(!value);
        if (progress != null) progress.setVisibility(value ? View.VISIBLE : View.GONE);
        if (status != null) status.setText(text);
    }

    private void openGame() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private EditText field(String hint, int type) {
        EditText e = new EditText(this); e.setHint(hint); e.setTextColor(0xffffffff); e.setHintTextColor(0xff91a8c1);
        e.setSingleLine(true); e.setInputType(type); e.setPadding(dp(14),dp(8),dp(14),dp(8));
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff5b7895));
        return e;
    }
    private LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1,-2); }
    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = matchWrap(); p.topMargin=dp(12); p.height=dp(52); return p;
    }

    @Override protected void onDestroy() { super.onDestroy(); io.shutdownNow(); }
}
