package com.mk.autoaccept;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.ToggleButton;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private LinearLayout containerStores, containerDestinations;
    private EditText etDelay;
    private ToggleButton toggleService;
    private List<FilterItemView> storeViews = new ArrayList<>();
    private List<FilterItemView> destViews = new ArrayList<>();

    private static class FilterItemView {
        CheckBox cb;
        EditText et;
        FilterItemView(View v) {
            cb = v.findViewById(R.id.cb_active);
            et = v.findViewById(R.id.et_keyword);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        containerStores = findViewById(R.id.container_stores);
        containerDestinations = findViewById(R.id.container_destinations);
        etDelay = findViewById(R.id.etDelay);
        toggleService = findViewById(R.id.toggleService);
        Button btnSave = findViewById(R.id.btnSave);

        // Create 20 slots for stores and destinations
        for (int i = 0; i < 20; i++) {
            View vStore = LayoutInflater.from(this).inflate(R.layout.item_filter, null);
            containerStores.addView(vStore);
            storeViews.add(new FilterItemView(vStore));

            View vDest = LayoutInflater.from(this).inflate(R.layout.item_filter, null);
            containerDestinations.addView(vDest);
            destViews.add(new FilterItemView(vDest));
        }

        loadSettings();

        btnSave.setOnClickListener(v -> saveSettings());

        toggleService.setOnClickListener(v -> {
            if (toggleService.isChecked()) {
                if (!isAccessibilityServiceEnabled()) {
                    Toast.makeText(this, "접근성 서비스를 활성화해주세요.", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                } else {
                    startService(new Intent(this, FloatingWidgetService.class));
                }
            } else {
                stopService(new Intent(this, FloatingWidgetService.class));
            }
        });
    }

    private void saveSettings() {
        try {
            JSONArray storeArray = new JSONArray();
            for (FilterItemView fiv : storeViews) {
                JSONObject obj = new JSONObject();
                obj.put("active", fiv.cb.isChecked());
                obj.put("keyword", fiv.et.getText().toString());
                storeArray.put(obj);
            }

            JSONArray destArray = new JSONArray();
            for (FilterItemView fiv : destViews) {
                JSONObject obj = new JSONObject();
                obj.put("active", fiv.cb.isChecked());
                obj.put("keyword", fiv.et.getText().toString());
                destArray.put(obj);
            }

            getSharedPreferences("MK_PREFS", MODE_PRIVATE).edit()
                    .putString("stores_json", storeArray.toString())
                    .putString("destinations_json", destArray.toString())
                    .putString("delay", etDelay.getText().toString())
                    .apply();

            Toast.makeText(this, "설정이 저장되었습니다.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadSettings() {
        try {
            String storesJson = getSharedPreferences("MK_PREFS", MODE_PRIVATE).getString("stores_json", "[]");
            JSONArray storeArray = new JSONArray(storesJson);
            for (int i = 0; i < storeArray.length() && i < 20; i++) {
                JSONObject obj = storeArray.getJSONObject(i);
                storeViews.get(i).cb.setChecked(obj.getBoolean("active"));
                storeViews.get(i).et.setText(obj.getString("keyword"));
            }

            String destsJson = getSharedPreferences("MK_PREFS", MODE_PRIVATE).getString("destinations_json", "[]");
            JSONArray destArray = new JSONArray(destsJson);
            for (int i = 0; i < destArray.length() && i < 20; i++) {
                JSONObject obj = destArray.getJSONObject(i);
                destViews.get(i).cb.setChecked(obj.getBoolean("active"));
                destViews.get(i).et.setText(obj.getString("keyword"));
            }

            etDelay.setText(getSharedPreferences("MK_PREFS", MODE_PRIVATE).getString("delay", "1000"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        String service = getPackageName() + "/" + AutoAcceptService.class.getCanonicalName();
        int accessibilityEnabled = 0;
        try {
            accessibilityEnabled = Settings.Secure.getInt(getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED);
        } catch (Settings.SettingNotFoundException e) {}
        if (accessibilityEnabled == 1) {
            String settingValue = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (settingValue != null) {
                for (String s : settingValue.split(":")) {
                    if (s.equalsIgnoreCase(service)) return true;
                }
            }
        }
        return false;
    }
}
