package com.nivaraone.nurse.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nivaraone.nurse.databinding.ActivitySignupBinding;
import com.nivaraone.nurse.utils.Constants;

import java.util.HashMap;
import java.util.Map;

public class SignupActivity extends AppCompatActivity {

    private ActivitySignupBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        binding = ActivitySignupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        binding.btnSignup.setOnClickListener(v -> validateAndProceed());
        binding.tvLoginLink.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void validateAndProceed() {
        String name = textOf(binding.etName);
        String phone = textOf(binding.etPhone);
        String email = textOf(binding.etEmail);
        String designation = textOf(binding.etDesignation);
        String password = textOf(binding.etPassword);
        String confirmPassword = textOf(binding.etConfirmPassword);

        clearErrors();

        if (TextUtils.isEmpty(name)) {
            binding.tilName.setError("Name is required");
            return;
        }
        if (TextUtils.isEmpty(phone) || phone.length() != 10) {
            binding.tilPhone.setError("Enter a valid 10-digit phone number");
            return;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Enter a valid email address");
            return;
        }
        if (TextUtils.isEmpty(designation)) {
            binding.tilDesignation.setError("Designation is required");
            return;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            binding.tilPassword.setError("Password must be at least 6 characters");
            return;
        }
        if (!password.equals(confirmPassword)) {
            binding.tilConfirmPassword.setError("Passwords do not match");
            return;
        }

        showLoading(true);
        createAccount(name, phone, email, designation, password);
    }

    private void createAccount(String name, String phone, String email,
                               String designation, String password) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        user.sendEmailVerification()
                                .addOnSuccessListener(unused -> {
                                    saveNurseProfile(user.getUid(), name, phone, email, designation);
                                })
                                .addOnFailureListener(e -> {
                                    showLoading(false);
                                    Toast.makeText(this, "Failed to send verification email: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Signup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void saveNurseProfile(String uid, String name, String phone, String email, String designation) {
        Map<String, Object> nurse = new HashMap<>();
        nurse.put("name", name);
        nurse.put("phone", phone);
        nurse.put("email", email);
        nurse.put("designation", designation);
        nurse.put(Constants.FIELD_ON_DUTY, false);
        nurse.put(Constants.FIELD_LATITUDE, 0.0);
        nurse.put(Constants.FIELD_LONGITUDE, 0.0);
        nurse.put("rating", 0.0);
        nurse.put("totalOrders", 0);
        nurse.put("completedOrders", 0);
        nurse.put(Constants.FIELD_CREATED_AT, Timestamp.now());

        db.collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .set(nurse)
                .addOnSuccessListener(unused -> {
                    showLoading(false);
                    Toast.makeText(this, "Verification email sent to " + email + ". Please verify and login.", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, LoginActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Profile creation failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private void clearErrors() {
        binding.tilName.setError(null);
        binding.tilPhone.setError(null);
        binding.tilEmail.setError(null);
        binding.tilDesignation.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);
    }

    private void showLoading(boolean show) {
        binding.progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.btnSignup.setEnabled(!show);
        binding.btnSignup.setText(show ? "Please wait..." : "Create account");
    }
}
