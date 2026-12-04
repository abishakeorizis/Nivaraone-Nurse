package com.nivaraone.nurse.ui.profile;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.ActivityProfileSettingsBinding;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;
import com.yalantis.ucrop.UCrop;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ProfileSettingsActivity extends AppCompatActivity {

    private ActivityProfileSettingsBinding binding;
    private FirebaseFirestore db;
    private SessionManager session;
    private final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    private final String[] CHENNAI_PLACES = {
            "Adyar", "Anna Nagar", "T. Nagar", "Velachery", "Mylapore", "Besant Nagar", 
            "Thiruvanmiyur", "Sholinganallur", "OMR", "ECR", "Tambaram", "Chromepet", 
            "Guindy", "Saidapet", "Chetpet", "Nungambakkam", "Egmore", "Triplicane", 
            "Royapettah", "Perambur", "Villivakkam", "Ambattur", "Avadi", "Porur", 
            "Poonamallee", "Medavakkam", "Pallikaranai", "Madipakkam", "Keelkattalai", 
            "Nanmangalam", "Sembakkam", "Selaiyur", "Perungudi", "Karapakkam", 
            "Thoraipakkam", "Injambakkam", "Akkarai", "Neelankarai", "Kottivakkam", "Palavakkam"
    };

    private String profileImageUrl = "";
    private long imageSignature = System.currentTimeMillis();
    private boolean isEditMode = false;
    private final List<String> currentLocs = new ArrayList<>();
    private Uri cameraImageUri;

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) startCrop(imageUri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> captureImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (cameraImageUri != null) startCrop(cameraImageUri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> cropImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri resultUri = UCrop.getOutput(result.getData());
                    if (resultUri != null) uploadCroppedImage(resultUri);
                } else if (result.getResultCode() == UCrop.RESULT_ERROR) {
                    Throwable cropError = UCrop.getError(result.getData());
                    Toast.makeText(this, "Crop error: " + (cropError != null ? cropError.getMessage() : ""), Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<Intent> mapPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String address = result.getData().getStringExtra("address");
                    binding.etAddress.setText(address);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();
        session = new SessionManager(this);

        int defaultStatusBarHeight = getStatusBarHeight();
        binding.toolbar.setPadding(
                binding.toolbar.getPaddingLeft(),
                defaultStatusBarHeight,
                binding.toolbar.getPaddingRight(),
                binding.toolbar.getPaddingBottom()
        );

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar, (v, insets) -> {
            androidx.core.graphics.Insets statusBarInsets = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.statusBars());
            int topPadding = Math.max(defaultStatusBarHeight, statusBarInsets.top);
            v.setPadding(v.getPaddingLeft(), topPadding, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        setupAutoComplete();
        loadCurrentProfile();
        setEditable(false);

        binding.btnChangeAvatar.setOnClickListener(v -> showImageSourceDialog());
        binding.btnSaveSettings.setOnClickListener(v -> saveProfileChanges());
        binding.btnSelectOnMap.setOnClickListener(v -> mapPickerLauncher.launch(new Intent(this, MapPickerActivity.class)));
    }

    private void setupAutoComplete() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, CHENNAI_PLACES);
        binding.actvLocations.setAdapter(adapter);
        binding.actvLocations.setOnItemClickListener((parent, view, position, id) -> {
            String selected = (String) parent.getItemAtPosition(position);
            addLocationChip(selected);
            binding.actvLocations.setText("");
        });
    }

    private void addLocationChip(String location) {
        if (currentLocs.size() >= 5) {
            Toast.makeText(this, "Maximum 5 locations allowed", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentLocs.contains(location)) return;

        currentLocs.add(location);
        Chip chip = new Chip(this);
        chip.setText(location);
        chip.setCloseIconVisible(isEditMode);
        chip.setOnCloseIconClickListener(v -> {
            binding.cgLocations.removeView(chip);
            currentLocs.remove(location);
        });
        binding.cgLocations.addView(chip);
    }

    private void setEditable(boolean editable) {
        isEditMode = editable;
        binding.etName.setEnabled(editable);
        binding.etAddress.setEnabled(editable);
        binding.btnSelectOnMap.setVisibility(editable ? View.VISIBLE : View.GONE);
        binding.rgTimeFormat.setEnabled(editable);
        for (int i = 0; i < binding.rgTimeFormat.getChildCount(); i++) {
            binding.rgTimeFormat.getChildAt(i).setEnabled(editable);
        }
        binding.cgShift.setEnabled(editable);
        for (int i = 0; i < binding.cgShift.getChildCount(); i++) {
            binding.cgShift.getChildAt(i).setEnabled(editable);
        }
        binding.tilLocations.setVisibility(editable ? View.VISIBLE : View.GONE);
        binding.btnSaveSettings.setVisibility(editable ? View.VISIBLE : View.GONE);
        binding.btnChangeAvatar.setVisibility(editable ? View.VISIBLE : View.GONE);

        // Update existing chips
        for (int i = 0; i < binding.cgLocations.getChildCount(); i++) {
            Chip chip = (Chip) binding.cgLocations.getChildAt(i);
            chip.setCloseIconVisible(editable);
        }
        invalidateOptionsMenu();
    }

    private void loadCurrentProfile() {
        // Load immediately from session to prevent placeholder jump
        String cachedUrl = session.getProfileImage();
        if (!cachedUrl.isEmpty()) {
            profileImageUrl = cachedUrl;
            // Use the cached image immediately, even before gender is known
            Glide.with(this).load(cachedUrl)
                    .into(binding.ivSettingsAvatar);
        }

        String nurseId = session.getNurseId();
        db.collection(Constants.COLLECTION_NURSES).document(nurseId).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        binding.etName.setText(doc.getString("name"));
                        binding.etAddress.setText(doc.getString("address"));
                        
                        String imageUrl = doc.getString("profileImage");
                        if (imageUrl != null && !imageUrl.equals(cachedUrl)) {
                            session.setProfileImage(imageUrl);
                        }
                        profileImageUrl = imageUrl != null ? imageUrl : "";
                        
                        String gender = doc.getString("gender");
                        int placeholder = "Female".equalsIgnoreCase(gender) ? R.drawable.female_dp : R.drawable.male_dp;

                        Glide.with(this)
                                .load(profileImageUrl)
                                .signature(new com.bumptech.glide.signature.ObjectKey(imageSignature))
                                .placeholder(binding.ivSettingsAvatar.getDrawable()) // Use current image as placeholder to avoid blink
                                .error(placeholder)
                                .into(binding.ivSettingsAvatar);

                        String timeFormat = doc.getString("prefTimeFormat");
                        if ("24h".equals(timeFormat)) binding.rb24h.setChecked(true);
                        else binding.rb12h.setChecked(true);

                        String shift = doc.getString("prefShift");
                        if ("Night".equals(shift)) binding.chipNight.setChecked(true);
                        else if ("Both".equals(shift)) binding.chipBoth.setChecked(true);
                        else binding.chipDay.setChecked(true);

                        List<String> locs = (List<String>) doc.get("prefLocations");
                        binding.cgLocations.removeAllViews();
                        currentLocs.clear();
                        if (locs != null) {
                            for (String l : locs) addLocationChip(l);
                        }
                        setEditable(false);
                    }
                });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuItem item = menu.add(0, 101, 0, isEditMode ? "Cancel" : "Edit");
        item.setIcon(isEditMode ? R.drawable.ic_close_white : R.drawable.ic_edit_white);
        item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == 101) {
            if (isEditMode) loadCurrentProfile(); // Cancel changes
            else setEditable(true);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showImageSourceDialog() {
        String[] options = {"Camera", "Gallery", "Remove Photo"};
        new AlertDialog.Builder(this)
                .setTitle("Update Profile Picture")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        launchCamera();
                    } else if (which == 1) {
                        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        pickImageLauncher.launch(intent);
                    } else {
                        removeProfilePhoto();
                    }
                })
                .show();
    }

    private void removeProfilePhoto() {
        new AlertDialog.Builder(this)
                .setTitle("Remove Photo")
                .setMessage("Are you sure you want to remove your profile photo?")
                .setPositiveButton("Remove", (d, w) -> {
                    profileImageUrl = "";
                    session.setProfileImage("");
                    imageSignature = System.currentTimeMillis();
                    
                    String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                    if (uid == null || uid.isEmpty()) uid = session.getNurseId();
                    
                    if (uid != null && !uid.isEmpty()) {
                        Map<String, Object> imgUpdate = new HashMap<>();
                        imgUpdate.put("profileImage", "");
                        db.collection(Constants.COLLECTION_NURSES).document(uid).update(imgUpdate);
                    }
                    loadCurrentProfile(); // Reload to show placeholder
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void launchCamera() {
        File photoFile = new File(getCacheDir(), "camera_temp.jpg");
        cameraImageUri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".provider", photoFile);

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
        captureImageLauncher.launch(intent);
    }

    private void startCrop(@NonNull Uri uri) {
        String destinationFileName = "crop_" + UUID.randomUUID().toString() + ".jpg";
        UCrop.Options options = new UCrop.Options();
        options.setCircleDimmedLayer(true);
        options.setShowCropFrame(false);
        options.setCompressionFormat(Bitmap.CompressFormat.JPEG);
        options.setCompressionQuality(80);
        options.setToolbarColor(getResources().getColor(R.color.primary_blue));
        options.setStatusBarColor(getResources().getColor(R.color.primary_blue));
        options.setActiveControlsWidgetColor(getResources().getColor(R.color.primary_blue));

        UCrop uCrop = UCrop.of(uri, Uri.fromFile(new File(getCacheDir(), destinationFileName)))
                .withAspectRatio(1, 1)
                .withMaxResultSize(800, 800)
                .withOptions(options);

        cropImageLauncher.launch(uCrop.getIntent(this));
    }

    private void uploadCroppedImage(Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (is != null) is.close();
            if (bitmap != null) {
                compressAndSend(bitmap);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error processing image", Toast.LENGTH_SHORT).show();
        }
    }

    private void compressAndSend(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        sendToBridge(baos.toByteArray());
    }

    private void sendToBridge(byte[] imageBytes) {
        String firebaseUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        final String userId = (firebaseUid != null && !firebaseUid.isEmpty()) ? firebaseUid : session.getNurseId();

        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Error: User ID not found", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(this, "Uploading profile picture...", Toast.LENGTH_SHORT).show();

        StorageReference storageRef = FirebaseStorage.getInstance("gs://nivaraone-healthcare.firebasestorage.app")
                .getReference()
                .child("profile_images/nurse_" + userId + ".jpg");

        storageRef.putBytes(imageBytes)
                .addOnSuccessListener(taskSnapshot -> {
                    taskSnapshot.getStorage().getDownloadUrl().addOnSuccessListener(uri -> {
                        profileImageUrl = uri.toString();
                        session.setProfileImage(profileImageUrl);
                        imageSignature = System.currentTimeMillis();

                        if (binding != null) {
                            Glide.with(ProfileSettingsActivity.this)
                                    .load(profileImageUrl)
                                    .signature(new com.bumptech.glide.signature.ObjectKey(imageSignature))
                                    .placeholder(binding.ivSettingsAvatar.getDrawable())
                                    .into(binding.ivSettingsAvatar);
                        }

                        Map<String, Object> imgUpdate = new HashMap<>();
                        imgUpdate.put("profileImage", profileImageUrl);

                        db.collection(Constants.COLLECTION_NURSES).document(userId)
                                .update(imgUpdate)
                                .addOnFailureListener(e -> android.util.Log.e("PROFILE_IMG", "Auto update failed", e));

                        Toast.makeText(ProfileSettingsActivity.this, "Profile image updated successfully!", Toast.LENGTH_SHORT).show();
                    }).addOnFailureListener(e -> {
                        Toast.makeText(ProfileSettingsActivity.this, "Failed to get download URL: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(ProfileSettingsActivity.this, "Upload Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void saveProfileChanges() {
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "Session expired. Please login again.", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = binding.etName.getText().toString().trim();
        String address = binding.etAddress.getText().toString().trim();
        if (name.isEmpty()) {
            binding.etName.setError("Name is required");
            return;
        }
        String timeFormat = binding.rb24h.isChecked() ? "24h" : "12h";
        String shift = "Day";
        if (binding.chipNight.isChecked()) shift = "Night";
        else if (binding.chipBoth.isChecked()) shift = "Both";

        Map<String, Object> update = new HashMap<>();
        update.put("name", name);
        update.put("address", address);
        update.put("profileImage", profileImageUrl);
        update.put("prefTimeFormat", timeFormat);
        update.put("prefShift", shift);
        update.put("prefLocations", currentLocs);

        binding.btnSaveSettings.setEnabled(false);
        binding.btnSaveSettings.setText("SAVING...");
        db.collection(Constants.COLLECTION_NURSES).document(uid)
                .update(update)
                .addOnSuccessListener(aVoid -> {
                    session.setNurseName(name);
                    Toast.makeText(this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                    setEditable(false);
                })
                .addOnFailureListener(e -> {
                    binding.btnSaveSettings.setEnabled(true);
                    binding.btnSaveSettings.setText("SAVE CHANGES");
                    Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private int getStatusBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        if (result <= 0) {
            result = (int) (32 * getResources().getDisplayMetrics().density);
        }
        return result;
    }
}
