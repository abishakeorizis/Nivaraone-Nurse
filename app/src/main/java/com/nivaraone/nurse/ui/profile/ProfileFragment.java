package com.nivaraone.nurse.ui.profile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.FragmentProfileBinding;
import com.nivaraone.nurse.model.Order;
import com.nivaraone.nurse.service.LocationTrackingService;
import com.nivaraone.nurse.ui.auth.LoginActivity;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;
import com.yalantis.ucrop.UCrop;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private FirebaseFirestore db;
    private SessionManager session;
    private com.google.firebase.firestore.ListenerRegistration profileListener;
    private com.google.firebase.firestore.ListenerRegistration statsListener;
    private String lastLoadedImageUrl = "";
    private long imageSignature = System.currentTimeMillis();

    private Uri cameraImageUri;

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) startCrop(imageUri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> captureImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    if (cameraImageUri != null) startCrop(cameraImageUri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> cropImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri resultUri = UCrop.getOutput(result.getData());
                    if (resultUri != null) {
                        try {
                            InputStream is = requireContext().getContentResolver().openInputStream(resultUri);
                            Bitmap bitmap = BitmapFactory.decodeStream(is);
                            if (is != null) is.close();
                            if (bitmap != null) {
                                compressAndSend(bitmap);
                            }
                        } catch (IOException e) {
                            Toast.makeText(requireContext(), "Failed to read image", Toast.LENGTH_SHORT).show();
                        }
                    }
                } else if (result.getResultCode() == UCrop.RESULT_ERROR && result.getData() != null) {
                    Throwable cropError = UCrop.getError(result.getData());
                    Toast.makeText(requireContext(), "Crop failed: " + (cropError != null ? cropError.getMessage() : ""), Toast.LENGTH_SHORT).show();
                }
            }
    );

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        session = new SessionManager(requireContext());

        setupListeners();
        loadProfileData();
        loadNurseStats();
    }

    private void setupListeners() {
        binding.ivAvatar.setOnClickListener(v -> showImageSourceDialog());
        binding.fabEditProfile.setOnClickListener(v -> showImageSourceDialog());
        binding.btnLogout.setOnClickListener(v -> logout());

        setupProfileMenu();
    }

    private void setupProfileMenu() {
        if (binding == null) return;

        // 1. My Visits & Roster
        binding.menuMyRides.tvMenuTitle.setText("My Visits & Roster");
        binding.menuMyRides.ivMenuIcon.setImageResource(R.drawable.ic_calendar);
        binding.menuMyRides.getRoot().setOnClickListener(v -> {
            if (getActivity() instanceof com.nivaraone.nurse.ui.home.MainActivity) {
                ((com.nivaraone.nurse.ui.home.MainActivity) getActivity()).navigateToAssignmentsTab();
            }
        });

        // 2. Profile & Account Settings
        binding.menuPayment.tvMenuTitle.setText("Profile & Account Settings");
        binding.menuPayment.ivMenuIcon.setImageResource(R.drawable.ic_settings);
        binding.menuPayment.getRoot().setOnClickListener(v -> openSettings());

        // 3. Duty Notifications
        binding.menuNotifications.tvMenuTitle.setText("Duty Notifications");
        binding.menuNotifications.ivMenuIcon.setImageResource(R.drawable.ic_bell);
        binding.menuNotifications.getRoot().setOnClickListener(v ->
                Toast.makeText(requireContext(), "No new notifications", Toast.LENGTH_SHORT).show()
        );

        // 4. Help & Support
        binding.menuHelp.tvMenuTitle.setText("Help & Support");
        binding.menuHelp.ivMenuIcon.setImageResource(R.drawable.ic_help);
        binding.menuHelp.getRoot().setOnClickListener(v -> showHelpSupportDialog());
    }

    private void showHelpSupportDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Nivaraone Support")
                .setMessage("Need assistance with your assignments or duty roster?\n\nContact Admin Helpline: +91 73051 75303")
                .setPositiveButton("Call Support", (dialog, which) -> {
                    Intent callIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:+917305175303"));
                    startActivity(callIntent);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showImageSourceDialog() {
        String[] options = {"Take Photo", "Choose from Gallery", "Remove Photo"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Profile Photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) openCamera();
                    else if (which == 1) openGallery();
                    else if (which == 2) removePhoto();
                })
                .show();
    }

    private void removePhoto() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Remove Profile Photo")
                .setMessage("Are you sure you want to remove your profile photo?")
                .setPositiveButton("Remove", (d, w) -> updateFirestoreProfileImage(""))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        pickImageLauncher.launch(intent);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        File photoFile = new File(requireContext().getCacheDir(), "profile_temp.jpg");
        cameraImageUri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", photoFile);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
        captureImageLauncher.launch(intent);
    }

    private void startCrop(Uri uri) {
        Uri destinationUri = Uri.fromFile(new File(requireContext().getCacheDir(), "cropped_profile.jpg"));
        UCrop.Options options = new UCrop.Options();
        options.setCircleDimmedLayer(true);
        options.setShowCropGrid(false);
        options.setCompressionFormat(Bitmap.CompressFormat.JPEG);
        options.setCompressionQuality(80);
        options.setToolbarColor(getResources().getColor(R.color.primary_blue));
        options.setStatusBarColor(getResources().getColor(R.color.primary_blue_dark));
        options.setToolbarWidgetColor(getResources().getColor(R.color.white));

        Intent cropIntent = UCrop.of(uri, destinationUri)
                .withAspectRatio(1, 1)
                .withMaxResultSize(512, 512)
                .withOptions(options)
                .getIntent(requireContext());

        cropImageLauncher.launch(cropIntent);
    }

    private void compressAndSend(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        sendToBridge(baos.toByteArray());
    }

    private void sendToBridge(byte[] imageBytes) {
        if (binding != null) binding.progressBar.setVisibility(View.VISIBLE);

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || uid.isEmpty()) {
            uid = session.getNurseId();
        }

        if (uid == null || uid.isEmpty()) {
            if (binding != null) binding.progressBar.setVisibility(View.GONE);
            Toast.makeText(requireContext(), "Error: User ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        final String finalUid = uid;

        StorageReference storageRef = FirebaseStorage.getInstance("gs://nivaraone-healthcare.firebasestorage.app")
                .getReference()
                .child("profile_images/nurse_" + uid + ".jpg");

        storageRef.putBytes(imageBytes)
                .addOnSuccessListener(taskSnapshot -> {
                    taskSnapshot.getStorage().getDownloadUrl().addOnSuccessListener(uri -> {
                        if (binding != null) binding.progressBar.setVisibility(View.GONE);
                        String profileImageUrl = uri.toString();
                        session.setProfileImage(profileImageUrl);
                        lastLoadedImageUrl = "";
                        imageSignature = System.currentTimeMillis();
                        updateFirestoreProfileImage(profileImageUrl);
                    }).addOnFailureListener(e -> {
                        saveBase64Fallback(finalUid, imageBytes);
                    });
                })
                .addOnFailureListener(e -> {
                    saveBase64Fallback(finalUid, imageBytes);
                });
    }

    private void saveBase64Fallback(String uid, byte[] imageBytes) {
        if (binding != null) binding.progressBar.setVisibility(View.GONE);
        String base64Image = "data:image/jpeg;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP);
        session.setProfileImage(base64Image);
        lastLoadedImageUrl = "";
        imageSignature = System.currentTimeMillis();
        updateFirestoreProfileImage(base64Image);
    }

    private void renderAvatarImage(String url, int placeholderRes) {
        if (binding == null) return;
        if (url == null || url.trim().isEmpty()) {
            binding.ivAvatar.setImageResource(placeholderRes);
            return;
        }

        if (url.startsWith("data:image/")) {
            try {
                String base64Data = url.substring(url.indexOf(",") + 1);
                byte[] decodedBytes = Base64.decode(base64Data, Base64.DEFAULT);
                Glide.with(ProfileFragment.this)
                        .load(decodedBytes)
                        .placeholder(placeholderRes)
                        .error(placeholderRes)
                        .diskCacheStrategy(DiskCacheStrategy.NONE)
                        .into(binding.ivAvatar);
                return;
            } catch (Exception ignored) {}
        }

        Glide.with(ProfileFragment.this)
                .load(url)
                .signature(new com.bumptech.glide.signature.ObjectKey(imageSignature))
                .placeholder(placeholderRes)
                .error(placeholderRes)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .into(binding.ivAvatar);
    }

    private void updateFirestoreProfileImage(String url) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || uid.isEmpty()) {
            uid = session.getNurseId();
        }
        
        if (uid == null || uid.isEmpty()) {
            Toast.makeText(requireContext(), "Error: User ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> updateMap = new HashMap<>();
        updateMap.put("profileImage", url);

        db.collection(Constants.COLLECTION_NURSES).document(uid)
                .update(updateMap)
                .addOnSuccessListener(aVoid -> {
                    session.setProfileImage(url);
                    Toast.makeText(requireContext(), "Profile photo updated successfully!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("PROFILE_UPDATE", "Error updating profile image", e);
                    Toast.makeText(requireContext(), "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void openSettings() {
        Intent intent = new Intent(requireContext(), ProfileSettingsActivity.class);
        startActivity(intent);
    }

    private void loadProfileData() {
        binding.tvNurseName.setText(session.getNurseName());
        binding.tvNursePhone.setText(session.getNursePhone());

        String cachedUrl = session.getProfileImage();
        if (!cachedUrl.isEmpty()) {
            lastLoadedImageUrl = cachedUrl;
            renderAvatarImage(cachedUrl, R.drawable.male_dp);
        }

        String nurseId = session.getNurseId();
        if (nurseId.isEmpty()) return;

        profileListener = db.collection(Constants.COLLECTION_NURSES)
                .document(nurseId)
                .addSnapshotListener((doc, e) -> {
                    if (doc != null && doc.exists() && binding != null) {
                        String imageUrl = doc.getString("profileImage");
                        
                        if (imageUrl != null && !imageUrl.equals(cachedUrl)) {
                            session.setProfileImage(imageUrl);
                        }
                        
                        String gender = doc.getString("gender");
                        int placeholder = "Female".equalsIgnoreCase(gender) ? R.drawable.female_dp : R.drawable.male_dp;

                        if (imageUrl != null && !imageUrl.isEmpty()) {
                            if (!imageUrl.equals(lastLoadedImageUrl)) {
                                lastLoadedImageUrl = imageUrl;
                                renderAvatarImage(imageUrl, placeholder);
                            }
                        } else {
                            lastLoadedImageUrl = "";
                            binding.ivAvatar.setImageResource(placeholder);
                        }

                        // Update name in real-time
                        binding.tvNurseName.setText(doc.getString("name"));

                        Double rating = doc.getDouble("rating");
                        if (rating == null) rating = 5.0;
                        binding.tvRatingText.setText(String.format(Locale.getDefault(), "%.1f", rating));
                        binding.rbNurseRating.setRating(rating.floatValue());
                    }
                });
    }

    private void loadNurseStats() {
        String nurseId = session.getNurseId();
        if (nurseId.isEmpty()) return;

        statsListener = db.collection(Constants.COLLECTION_ORDERS)
                .addSnapshotListener((all, error) -> {
                    if (error != null || all == null || binding == null) return;
                    int totalShifts = 0;
                    int completedShifts = 0;
                    int pendingShifts = 0;

                    for (com.google.firebase.firestore.DocumentSnapshot doc : all.getDocuments()) {
                        try {
                            Order order = doc.toObject(Order.class);
                            if (order == null) continue;

                            if (order.getDailySchedule() != null && !order.getDailySchedule().isEmpty()) {
                                for (Map<String, Object> day : order.getDailySchedule()) {
                                    String dNurseId = String.valueOf(day.get("nurseId") != null ? day.get("nurseId") : "");
                                    String dNurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "");

                                    if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseMatching(dNurseId, dNurseName, session)) {
                                        totalShifts++;
                                        String dStatus = String.valueOf(day.get("status") != null ? day.get("status") : "pending").toLowerCase();
                                        if ("completed".equalsIgnoreCase(dStatus)) {
                                            completedShifts++;
                                        } else {
                                            pendingShifts++;
                                        }
                                    }
                                }
                            } else if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseMatching(order.getNurseId(), order.getNurseName(), session)) {
                                totalShifts++;
                                String status = order.getStatus() != null ? order.getStatus() : "";
                                if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
                                    completedShifts++;
                                } else {
                                    pendingShifts++;
                                }
                            }
                        } catch (Exception ignored) {}
                    }

                    if (binding != null) {
                        binding.tvTotalOrders.setText(String.valueOf(totalShifts));
                        binding.tvCompletedOrders.setText(String.valueOf(completedShifts));
                        binding.tvPendingOrders.setText(String.valueOf(pendingShifts));
                    }
                });
    }

    private void logout() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Logout", (d, w) -> performLogout())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performLogout() {
        session.setOnDuty(false);

        Intent intent = new Intent(requireContext(), LocationTrackingService.class);
        intent.setAction(LocationTrackingService.ACTION_STOP_SERVICE);
        requireContext().startService(intent);

        String nurseId = session.getNurseId();
        if (!nurseId.isEmpty()) {
            Map<String, Object> update = new HashMap<>();
            update.put("onDuty", false);
            update.put("fcmToken", "");
            db.collection(Constants.COLLECTION_NURSES).document(nurseId).update(update);
            FirebaseMessaging.getInstance().unsubscribeFromTopic("nurse_" + nurseId);
        }

        FirebaseAuth.getInstance().signOut();
        session.clearSession();

        Intent loginIntent = new Intent(requireContext(), LoginActivity.class);
        loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(loginIntent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (profileListener != null) profileListener.remove();
        if (statsListener != null) statsListener.remove();
        binding = null;
    }
}
