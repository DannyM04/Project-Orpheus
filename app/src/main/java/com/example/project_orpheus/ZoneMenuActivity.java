package com.example.project_orpheus;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class ZoneMenuActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_zone_menu);
        Button Create = findViewById(R.id.zoneMenuCreate_btn);
        Button Return = findViewById(R.id.zoneMenuReturn_btn);
        Button Delete = findViewById(R.id.zoneMenuDelete_btn);

        Delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(ZoneMenuActivity.this, ZoneDeleteActivity.class);
                startActivity(i);
            }
        });

        Return.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(ZoneMenuActivity.this, HubActivity.class);
                startActivity(i);
            }
        });

        Create.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(ZoneMenuActivity.this, ZoneCreateActivity.class);
                startActivity(i);
            }
        });
    }
}