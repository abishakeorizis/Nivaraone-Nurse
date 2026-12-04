package com.nivaraone.nurse.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseException;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.ActivityOtpVerificationBinding;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class OtpVerificationActivity extends AppCompatActivity {

    private ActivityOtpVerificationBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private SessionManager session;

    private String name, phone, email, designation, password;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private CountDownTimer resendCountdown;
    private boolean isLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOtpVerificationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        session = new SessionManager(this);

        name = getIntent().getStringExtra("name");
        phone = getIntent().getStringExtra("phone");
        email = getIntent().getStringExtra("email");
        designation = getIntent().getStringExtra("designation");
        password = getIntent().getStringExtra("password");
        isLogin = getIntent().getBooleanExtra("isLogin", false);

        if (phone == null) {
            finish();
            return;
        }

        if (isLogin) {
            binding.btnVerifyOtp.setText(R.string.verify_and_login);
        }

        binding.tvPhoneNumber.setText("+91 " + phone);

        sendOtp(phone, false);

        binding.btnVerifyOtp.setOnClickListener(v -> verifyOtp());
        binding.tvResendOtp.setOnClickListener(v -> sendOtp(phone, true));
    }

    private void sendOtp(String phoneNumber, boolean isResend) {
        showLoading(true);
        binding.tvResendOtp.setVisibility(View.GONE);

        PhoneAuthOptions.Builder builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber("+91" + phoneNumber)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(verificationCallbacks);

        if (isResend && resendToken != null) {
            builder.setForceResendingToken(resendToken);
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build());

        if (isResend) {
            Toast.makeText(this, "OTP resent", Toast.LENGTH_SHORT).show();
        }
    }

    private final PhoneAuthProvider.OnVerificationStateChangedCallbacks verificationCallbacks =
            new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

        @Override
        public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
            // Auto-retrieval — OTP was detected automatically by the system
            String code = credential.getSmsCode();
            if (code != null) {
                binding.etOtp.setText(code);
            }
            showLoading(false);
        }

        @Override
        public void onVerificationFailed(@NonNull FirebaseException e) {
            showLoading(false);
            String message = e.getMessage();
            if (e instanceof FirebaseAuthInvalidCredentialsException) {
                message = "Invalid phone number format.";
            }
            // Log the full error for debugging
            android.util.Log.e("OTP_AUTH", "Verification failed", e);
            Toast.makeText(OtpVerificationActivity.this, "OTP failed: " + message, Toast.LENGTH_LONG).show();
        }

        @Override
        public void onCodeSent(@NonNull String verifId,
                                @NonNull PhoneAuthProvider.ForceResendingToken token) {
            verificationId = verifId;
            resendToken = token;
            showLoading(false);
            Toast.makeText(OtpVerificationActivity.this,
                    "OTP sent to +91" + phone, Toast.LENGTH_SHORT).show();
            startResendTimer();
        }
    };

    private void startResendTimer() {
        binding.tvTimer.setVisibility(View.VISIBLE);
        binding.tvResendOtp.setVisibility(View.GONE);

        if (resendCountdown != null) resendCountdown.cancel();
        resendCountdown = new CountDownTimer(30_000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                binding.tvTimer.setText("Resend OTP in " + (millisUntilFinished / 1000) + "s");
            }

            @Override
            public void onFinish() {
                binding.tvTimer.setVisibility(View.GONE);
                binding.tvResendOtp.setVisibility(View.VISIBLE);
            }
        }.start();
    }

    private void verifyOtp() {
        String otp = binding.etOtp.getText() != null ? binding.etOtp.getText().toString().trim() : "";

        if (TextUtils.isEmpty(otp) || otp.length() != 6) {
            binding.tilOtp.setError("Enter a valid 6-digit OTP");
            return;
        }
        binding.tilOtp.setError(null);

        if (verificationId == null) {
            Toast.makeText(this, "Please wait for OTP to be sent", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading(true);
        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, otp);
        signInWithPhoneCredential(credential);
    }

    private void signInWithPhoneCredential(PhoneAuthCredential credential) {
        // Verify the OTP credential first (this confirms ownership of the phone number)
        auth.signInWithCredential(credential).addOnCompleteListener(new OnCompleteListener<AuthResult>() {
            @Override
            public void onComplete(@NonNull Task<AuthResult> task) {
                if (task.isSuccessful()) {
                    // Phone verified successfully
                    if (isLogin) {
                        fetchNurseProfileAndLogin();
                    } else {
                        // link email/password credential so the nurse can log in with phone+password
                        linkEmailPasswordCredential();
                    }
                } else {
                    showLoading(false);
                    String msg = "Invalid OTP. Please try again.";
                    if (task.getException() instanceof FirebaseAuthInvalidCredentialsException) {
                        msg = "The OTP you entered is incorrect.";
                    }
                    Toast.makeText(OtpVerificationActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void fetchNurseProfileAndLogin() {
        String uid = auth.getCurrentUser().getUid();
        db.collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    showLoading(false);
                    if (doc.exists()) {
                        String name = doc.getString("name");
                        String phone = doc.getString("phone");
                        session.saveLoginSession(uid, name != null ? name : "Nurse", phone != null ? phone : "");
                        Toast.makeText(this, "Welcome back!", Toast.LENGTH_SHORT).show();
                        goToMain();
                    } else {
                        Toast.makeText(this, "Profile not found. Please sign up.", Toast.LENGTH_LONG).show();
                        auth.signOut();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to load profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void linkEmailPasswordCredential() {
        String authEmail = phone + "@nivaraone.nurse";

        com.google.firebase.auth.AuthCredential emailCredential =
                com.google.firebase.auth.EmailAuthProvider.getCredential(authEmail, password);

        if (auth.getCurrentUser() == null) {
            showLoading(false);
            Toast.makeText(this, "Verification session expired. Try again.", Toast.LENGTH_SHORT).show();
            return;
        }

        auth.getCurrentUser().linkWithCredential(emailCredential)
                .addOnSuccessListener(authResult -> saveNurseProfile())
                .addOnFailureListener(e -> {
                    showLoading(false);
                    if (e instanceof com.google.firebase.auth.FirebaseAuthUserCollisionException) {
                        // This phone number's auth user already has an email/password
                        // credential linked from a previous signup attempt — most likely
                        // this nurse already has an account. Don't lose their progress;
                        // try saving/refreshing the Firestore profile instead of failing.
                        saveNurseProfile();
                    } else {
                        Toast.makeText(this,
                                "Account setup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveNurseProfile() {
        String uid = auth.getCurrentUser().getUid();

        Map<String, Object> nurse = new HashMap<>();
        nurse.put("name", name);
        nurse.put("phone", phone);
        nurse.put("email", TextUtils.isEmpty(email) ? "" : email);
        nurse.put("designation", designation);
        nurse.put(Constants.FIELD_ON_DUTY, false);
        nurse.put(Constants.FIELD_LATITUDE, 0.0);
        nurse.put(Constants.FIELD_LONGITUDE, 0.0);
        nurse.put("rating", 0.0);
        nurse.put("totalOrders", 0);
        nurse.put("completedOrders", 0);
        nurse.put("phoneVerified", true);
        nurse.put(Constants.FIELD_CREATED_AT, Timestamp.now());

        db.collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .set(nurse)
                .addOnSuccessListener(unused -> {
                    showLoading(false);
                    session.saveLoginSession(uid, name, phone);
                    Toast.makeText(this, "Account created successfully!", Toast.LENGTH_SHORT).show();
                    goToMain();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this,
                            "Failed to save profile: " + e.getMessage(), Toast.LENGTH_LONG).show();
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
        binding.btnVerifyOtp.setEnabled(!show);
        if (show) {
            binding.btnVerifyOtp.setText("Verifying...");
        } else {
            binding.btnVerifyOtp.setText(isLogin ? R.string.verify_and_login : R.string.verify_and_create);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (resendCountdown != null) resendCountdown.cancel();
    }
}
