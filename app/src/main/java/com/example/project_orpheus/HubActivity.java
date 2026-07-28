package com.example.project_orpheus;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.view.View;
import android.widget.Button;

import android.os.Bundle;

public class HubActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hub);
        Button settings = findViewById(R.id.hubSettings_btn);
        Button Local = findViewById(R.id.hubLocal_btn);
        Button Zone = findViewById(R.id.hubZone_btn);
        Button Start = findViewById(R.id.hubStart_btn);

        Start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(HubActivity.this, StartActivity.class);
                startActivity(i);
            }
        });

        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(HubActivity.this, SettingsActivity.class);
                startActivity(i);
            }
        });


        Local.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(HubActivity.this, LocalPlayMenuActivity.class);
                startActivity(i);
            }
        });

        Zone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(HubActivity.this, ZoneMenuActivity.class);
                startActivity(i);
            }
        });


    }
}