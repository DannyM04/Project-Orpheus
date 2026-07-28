package com.example.project_orpheus;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Switch;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.applyTheme(this);
        SharedPreferences lightMode = getSharedPreferences("settings", MODE_PRIVATE);
        boolean usePink = lightMode.getBoolean("darkMode", false); // true = Pink, false = Blue

        if (usePink) {
            setTheme(R.style.Theme_P3P_Pink);
        } else {
            setTheme(R.style.Theme_P3P_Blue);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        // UI references
        Switch lightSwitch = findViewById(R.id.settingsLight_switch);
        Button Return = findViewById(R.id.settingsReturn_btn);

        // Restores the switch to the saved theme
        lightSwitch.setChecked(usePink);

        // Theme switch: pink or blue
        lightSwitch.setOnCheckedChangeListener((button, isChecked) -> {

            // Saves the new theme choice
            SharedPreferences.Editor editor = lightMode.edit();
            editor.putBoolean("darkMode", isChecked);
            editor.apply();

            // Reloads the activity so the theme takes effect
            recreate();
        });


        // Returns to the hub
        Return.setOnClickListener(view -> {
            startActivity(new Intent(SettingsActivity.this, HubActivity.class));
        });
    }
}
