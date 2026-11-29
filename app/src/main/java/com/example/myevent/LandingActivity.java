package com.example.myevent;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

public class LandingActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_landing);

        Button btnCreateEvent = findViewById(R.id.btnCreateEvent);
        Button btnJoinEvent = findViewById(R.id.btnJoinEvent);

        btnCreateEvent.setOnClickListener(v -> {
            Intent intent = new Intent(LandingActivity.this, MainActivity.class);
            startActivity(intent);
        });

        btnJoinEvent.setOnClickListener(v -> {
            Intent intent = new Intent(LandingActivity.this, GuestEntryActivity.class);
            startActivity(intent);
        });
    }
}
