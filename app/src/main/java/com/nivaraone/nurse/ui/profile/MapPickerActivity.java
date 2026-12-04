package com.nivaraone.nurse.ui.profile;

import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.nivaraone.nurse.databinding.ActivityMapPickerBinding;

import java.util.List;
import java.util.Locale;

public class MapPickerActivity extends AppCompatActivity implements OnMapReadyCallback {

    private ActivityMapPickerBinding binding;
    private GoogleMap googleMap;
    private String pickedAddress = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMapPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.mapView.onCreate(savedInstanceState);
        binding.mapView.getMapAsync(this);

        binding.btnConfirmLocation.setOnClickListener(v -> {
            if (pickedAddress.isEmpty()) {
                Toast.makeText(this, "Please pick a valid location", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent data = new Intent();
            data.putExtra("address", pickedAddress);
            setResult(RESULT_OK, data);
            finish();
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        LatLng chennai = new LatLng(13.0827, 80.2707);
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(chennai, 12f));

        googleMap.setOnCameraIdleListener(() -> {
            LatLng center = googleMap.getCameraPosition().target;
            fetchAddress(center);
        });
    }

    private void fetchAddress(LatLng latLng) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1);
            if (addresses != null && !addresses.isEmpty()) {
                pickedAddress = addresses.get(0).getAddressLine(0);
                binding.tvPickedAddress.setText(pickedAddress);
            }
        } catch (Exception e) {
            pickedAddress = "";
            binding.tvPickedAddress.setText("Unable to fetch address here");
        }
    }

    @Override protected void onResume() { super.onResume(); binding.mapView.onResume(); }
    @Override protected void onPause() { super.onPause(); binding.mapView.onPause(); }
    @Override protected void onStop() { super.onStop(); binding.mapView.onStop(); }
    @Override protected void onDestroy() { super.onDestroy(); binding.mapView.onDestroy(); }
    @Override public void onLowMemory() { super.onLowMemory(); binding.mapView.onLowMemory(); }
}
