package com.example.myevent;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class LandingActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Check if an organizer is already logged in (and not anonymous)
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser != null && !currentUser.isAnonymous()) {
            // Check if the logged-in organizer already has an event in Firebase Realtime Database
            DatabaseReference eventRef = FirebaseDatabase.getInstance().getReference("events").child(currentUser.getUid());
            eventRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Intent intent;
                    if (snapshot.exists()) {
                        // If event exists, go straight to MenuActivity
                        intent = new Intent(LandingActivity.this, MenuActivity.class);
                    } else {
                        // If no event yet, go to EventCreationActivity
                        intent = new Intent(LandingActivity.this, EventCreationActivity.class);
                    }
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    // If database read fails, show welcome screen normally
                    setContentView(R.layout.activity_landing);
                    setupWelcomeScreen();
                }
            });
            return;
        }

        // If not logged in, show the welcome screen
        setContentView(R.layout.activity_landing);
        setupWelcomeScreen();
    }

    private void setupWelcomeScreen() {
        Button btnCreateEvent = findViewById(R.id.btnCreateEvent);
        Button btnJoinEvent = findViewById(R.id.btnJoinEvent);

        // Organizer button -> opens Login / Registration screen
        btnCreateEvent.setOnClickListener(v -> {
            Intent intent = new Intent(LandingActivity.this, MainActivity.class);
            startActivity(intent);
        });

        // Guest button -> opens Guest Entry screen
        btnJoinEvent.setOnClickListener(v -> {
            Intent intent = new Intent(LandingActivity.this, GuestEntryActivity.class);
            startActivity(intent);
        });
    }
}
