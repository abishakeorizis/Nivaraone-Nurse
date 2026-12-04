package com.nivaraone.nurse.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.ActivityLoginBinding;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.util.HashMap;
import java.util.Map;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        session = new SessionManager(this);

        setupGoogleSignIn();

        binding.btnLogin.setOnClickListener(v -> attemptLogin());
        binding.btnLoginOtp.setOnClickListener(v -> forgotPassword());
        binding.btnGoogle.setOnClickListener(v -> signInWithGoogle());
        binding.tvSignupLink.setOnClickListener(v ->
                startActivity(new Intent(this, SignupActivity.class)));

        // Check if user is already authenticated but needs phone registration
        if (auth.getCurrentUser() != null && (!session.isLoggedIn() || TextUtils.isEmpty(session.getNursePhone()))) {
            fetchNurseProfile(auth.getCurrentUser().getUid());
        }
    }

    private static final int RC_SIGN_IN = 9001;
    private GoogleSignInClient googleSignInClient;

    private void setupGoogleSignIn() {
        GoogleSignInOptions gso;
        String webClientId = "698380209121-s9ob07q8msrkuc06tiglrah2m93mhm1o.apps.googleusercontent.com";
        try {
            int resId = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
            if (resId != 0 && !getString(resId).isEmpty()) {
                webClientId = getString(resId);
            }
        } catch (Exception ignored) {}

        gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build();

        googleSignInClient = GoogleSignIn.getClient(this, gso);
    }

    private void signInWithGoogle() {
        if (googleSignInClient == null) setupGoogleSignIn();
        showLoading(true);
        // Always sign out cached Google account first to force Account Chooser page
        googleSignInClient.signOut().addOnCompleteListener(this, task -> {
            showLoading(false);
            Intent signInIntent = googleSignInClient.getSignInIntent();
            startActivityForResult(signInIntent, RC_SIGN_IN);
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_SIGN_IN) {
            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                if (account != null && account.getIdToken() != null && !account.getIdToken().isEmpty()) {
                    firebaseAuthWithGoogle(account.getIdToken(), account.getDisplayName(), account.getEmail());
                } else if (account != null) {
                    fetchOrCreateGoogleNurseProfile(account.getId(), account.getDisplayName(), account.getEmail());
                }
            } catch (ApiException e) {
                Toast.makeText(this, "Google Sign-In: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void firebaseAuthWithGoogle(String idToken, String name, String email) {
        showLoading(true);
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);

        auth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        fetchOrCreateGoogleNurseProfile(user.getUid(), name, email);
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Authentication failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void fetchOrCreateGoogleNurseProfile(String uid, String googleName, String googleEmail) {
        db.collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        showLoading(false);
                        String name = doc.getString("name");
                        String phone = doc.getString("phone");
                        String displayName = name != null && !name.trim().isEmpty() ? name : (googleName != null ? googleName : "Nurse");
                        if (phone != null && !phone.trim().isEmpty() && phone.trim().length() >= 10) {
                            session.saveLoginSession(uid, displayName, phone);
                            goToMain();
                        } else {
                            showPhoneNumberDialog(uid, displayName, googleEmail);
                        }
                    } else {
                        String displayName = googleName != null && !googleName.trim().isEmpty() ? googleName : "Nurse";
                        Map<String, Object> nurse = new HashMap<>();
                        nurse.put("name", displayName);
                        nurse.put("email", googleEmail != null ? googleEmail : "");
                        nurse.put("phone", "");
                        nurse.put("designation", "Staff Nurse");
                        nurse.put(Constants.FIELD_ON_DUTY, false);
                        nurse.put(Constants.FIELD_LATITUDE, 0.0);
                        nurse.put(Constants.FIELD_LONGITUDE, 0.0);
                        nurse.put("rating", 5.0);
                        nurse.put("totalOrders", 0);
                        nurse.put("completedOrders", 0);
                        nurse.put(Constants.FIELD_CREATED_AT, Timestamp.now());

                        db.collection(Constants.COLLECTION_NURSES)
                                .document(uid)
                                .set(nurse)
                                .addOnSuccessListener(unused -> {
                                    showLoading(false);
                                    showPhoneNumberDialog(uid, displayName, googleEmail);
                                })
                                .addOnFailureListener(e -> {
                                    showLoading(false);
                                    Toast.makeText(this, "Profile creation failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to check profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showPhoneNumberDialog(String uid, String nurseName, String googleEmail) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_phone_required, null);
        dialog.setContentView(dialogView);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        ImageView btnClose = dialogView.findViewById(R.id.btnClosePhoneDialog);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                dialog.dismiss();
                if (googleSignInClient != null) {
                    googleSignInClient.signOut();
                }
                if (auth != null) {
                    auth.signOut();
                }
                session.clearSession();
                Toast.makeText(LoginActivity.this, "Sign-in cancelled", Toast.LENGTH_SHORT).show();
            });
        }

        TextInputLayout tilPhone = dialogView.findViewById(R.id.tilPhoneNumber);
        TextInputEditText etPhone = dialogView.findViewById(R.id.etPhoneNumber);
        MaterialButton btnSubmit = dialogView.findViewById(R.id.btnSubmitPhone);
        ProgressBar pbLoading = dialogView.findViewById(R.id.pbPhoneLoading);

        btnSubmit.setOnClickListener(v -> {
            String phone = etPhone.getText() != null ? etPhone.getText().toString().trim() : "";
            tilPhone.setError(null);

            if (TextUtils.isEmpty(phone) || phone.length() != 10) {
                tilPhone.setError("Please enter a valid 10-digit mobile number");
                return;
            }

            btnSubmit.setEnabled(false);
            if (pbLoading != null) pbLoading.setVisibility(View.VISIBLE);

            db.collection(Constants.COLLECTION_NURSES)
                    .document(uid)
                    .update("phone", phone)
                    .addOnSuccessListener(aVoid -> {
                        if (pbLoading != null) pbLoading.setVisibility(View.GONE);
                        dialog.dismiss();
                        session.saveLoginSession(uid, nurseName, phone);
                        Toast.makeText(LoginActivity.this, "Welcome " + nurseName + "!", Toast.LENGTH_SHORT).show();
                        goToMain();
                    })
                    .addOnFailureListener(e -> {
                        btnSubmit.setEnabled(true);
                        if (pbLoading != null) pbLoading.setVisibility(View.GONE);
                        Toast.makeText(LoginActivity.this, "Failed to update phone number: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        dialog.show();
    }

    private void forgotPassword() {
        String email = binding.etEmail.getText() != null
                ? binding.etEmail.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Enter your registered email to reset password");
            return;
        }

        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> Toast.makeText(this, "Password reset link sent to your email", Toast.LENGTH_LONG).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void attemptLogin() {
        String email = binding.etEmail.getText() != null
                ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null
                ? binding.etPassword.getText().toString().trim() : "";

        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Valid email is required");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Password is required");
            return;
        }

        showLoading(true);

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        if (user.isEmailVerified()) {
                            fetchNurseProfile(user.getUid());
                        } else {
                            showLoading(false);
                            Toast.makeText(this, "Please verify your email before logging in. Check your inbox.", Toast.LENGTH_LONG).show();
                            auth.signOut();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this,
                            "Login failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void fetchNurseProfile(String uid) {
        db.collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    showLoading(false);
                    if (doc.exists()) {
                        String name = doc.getString("name");
                        String phone = doc.getString("phone");
                        String displayName = name != null && !name.trim().isEmpty() ? name : "Nurse";
                        if (phone != null && !phone.trim().isEmpty() && phone.trim().length() >= 10) {
                            session.saveLoginSession(uid, displayName, phone);
                            goToMain();
                        } else {
                            showPhoneNumberDialog(uid, displayName, doc.getString("email"));
                        }
                    } else {
                        Toast.makeText(this,
                                "Nurse profile not found. Contact admin.",
                                Toast.LENGTH_LONG).show();
                        auth.signOut();
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this,
                            "Failed to load profile. Try again.",
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void goToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showLoading(boolean show) {
        binding.progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.btnLogin.setEnabled(!show);
        binding.btnLogin.setText(show ? "..." : "Log in");
    }
}
