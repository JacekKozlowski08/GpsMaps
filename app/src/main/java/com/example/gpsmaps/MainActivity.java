package com.example.gpsmaps;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.material.navigationrail.NavigationRailView;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int LOCATION_PERMISSION_REQUEST = 100;
    private TextView bestprovider;
    private TextView latitude;
    private TextView longitude;
    private TextView archivalData;
    private LocationManager locationManager;
    private MapView osm;
    private MapController mapController;
    private Marker marker;
    private String bestProvider;
    private NavigationRailView navigationRail;
    private TextView text_gps;
    private TextView text_network;
    private Location currentLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context context = getApplicationContext();
        Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context));
        setContentView(R.layout.activity_main);

        navigationRail = findViewById(R.id.navigationRail);
        text_gps = findViewById(R.id.text_gps);
        text_network = findViewById(R.id.text_network);

        navigationRail.setOnItemSelectedListener(item -> {

            if (item.getItemId() == R.id.menu_sms) {
                sendCoordinatesSMS();
                return true;
            }else if (item.getItemId() == R.id.menu_share) {
                shareCoordinates();
                return true;
            }
            return true;

        });

        bestprovider = findViewById(R.id.bestprovider);
        latitude = findViewById(R.id.latitude);
        longitude = findViewById(R.id.longitude);
        archivalData = findViewById(R.id.archival_data);
        osm = findViewById(R.id.osm);

        osm.setTileSource(new XYTileSource(
                "CyclOSM", 0, 20, 256, ".png",
                new String[]{
                        "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/",
                        "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"
                },
                "© OpenStreetMap contributors, CyclOSM"
        ));
        osm.setBuiltInZoomControls(true);
        osm.setMultiTouchControls(true);
        mapController = (MapController) osm.getController();
        mapController.setZoom(15.0);
        marker = new Marker(osm);
        marker.setTitle("Moja lokalizacja");
        osm.getOverlays().add(marker);
        marker.setIcon(getResources().getDrawable(R.drawable.marker));

        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        archivalData.setText("Measurement readings:\n\n");

        if (hasLocationPermission()) {
            startLocationUpdates();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST
            );
        }
        checkGPSandNetwork();
    }

    private void sendCoordinatesSMS() {

        if (currentLocation == null) {
            Toast.makeText(this, "Brak lokalizacji GPS", Toast.LENGTH_SHORT).show();
            return;
        }

        double lat = currentLocation.getLatitude();
        double lon = currentLocation.getLongitude();

        String message =lat + " " + lon;

        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("smsto:"));
        intent.putExtra("sms_body", message);

        startActivity(intent);
    }


    private void shareCoordinates() {

        if (currentLocation == null) {
            Toast.makeText(this, "Brak lokalizacji GPS", Toast.LENGTH_SHORT).show();
            return;
        }

        double lat = currentLocation.getLatitude();
        double lon = currentLocation.getLongitude();

        String message =lat + " " + lon;

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, message);

        startActivity(Intent.createChooser(intent, "Udostępnij wyniki"));
    }


    private void checkGPSandNetwork() {

        boolean gpsEnabled = locationManager.isProviderEnabled(
                LocationManager.GPS_PROVIDER
        );

        ConnectivityManager connectivityManager =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);

        Network network = connectivityManager.getActiveNetwork();

        boolean internetEnabled = network != null;

        if (gpsEnabled) {
            text_gps.setText("GPS: dostępny");
            text_gps.setTextColor(Color.GREEN);
        } else {
            text_gps.setText("GPS: niedostępny");
            text_gps.setTextColor(Color.RED);
        }

        if (internetEnabled) {
            text_network.setText("Internet: dostępny");
            text_network.setTextColor(Color.GREEN);
        } else {
            text_network.setText("Internet: niedostępny");
            text_network.setTextColor(Color.RED);
        }
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }


    private void startLocationUpdates() {
        if (!hasLocationPermission()) return;

        Criteria criteria = new Criteria();
        bestProvider = locationManager.getBestProvider(criteria, true);

        if (bestProvider == null) {
            bestprovider.setText("Brak dostępnego dostawcy lokalizacji");
            return;
        }

        bestprovider.setText("Best provider: " + bestProvider);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Location lastLocation = locationManager.getLastKnownLocation(bestProvider);
        if (lastLocation != null) {
            updateMap(lastLocation);
        }

        locationManager.requestLocationUpdates(bestProvider, 5000, 1, this);
    }

    private void updateMap(Location location) {
        currentLocation = location;
        double lat = location.getLatitude();
        double lon = location.getLongitude();

        latitude.setText("Latitude: " + lat);
        longitude.setText("Longitude: " + lon);
        archivalData.append(lat + " : " + lon + "\n");

        GeoPoint point = new GeoPoint(lat, lon);
        mapController.setCenter(point);
        marker.setPosition(point);
        osm.invalidate();
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        updateMap(location);
        Toast.makeText(this, "Location updated", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (hasLocationPermission()) {
                startLocationUpdates();
            } else {
                Toast.makeText(this, "Brak uprawnienia do lokalizacji", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (osm != null) {
            osm.onResume();
        }

        if (locationManager != null) {
            checkGPSandNetwork();

            if (hasLocationPermission()) {
                startLocationUpdates();
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (osm != null) osm.onPause();
        if (locationManager != null && hasLocationPermission()) {
            locationManager.removeUpdates(this);
        }
    }
}
