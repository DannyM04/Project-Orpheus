package com.example.project_orpheus;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.view.View;
import android.widget.Button;

import android.os.Bundle;

public class LocalPlayMenuActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_local_play_menu);

        Button Return = findViewById(R.id.playMenuReturn_btn);
        Button Create = findViewById(R.id.createPlay_btn);
        Button Edit = findViewById(R.id.editPlay_btn);
        Button Outdoor = findViewById(R.id.outdoor_btn);

        Outdoor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(LocalPlayMenuActivity.this, SetOutdoorActivity.class);
                startActivity(i);
            }
        });



        Create.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(LocalPlayMenuActivity.this, PlaylistCreateActivity.class);
                startActivity(i);
            }
        });


        Return.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(LocalPlayMenuActivity.this, HubActivity.class);
                startActivity(i);
            }
        });

        Edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(LocalPlayMenuActivity.this, PlaylistEditActivity.class);
                startActivity(i);
            }
        });



    }
}