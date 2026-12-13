package com.example.myevent;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MenuActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private DatabaseReference eventRef;

    private TextView tvEventName, tvEventDate, tvCountdown;
    private String eventLocation = "";
    private CountDownTimer countDownTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_menu);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.menuMain), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        mAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = mAuth.getCurrentUser();

        TextView tvWelcome = findViewById(R.id.tvWelcome);
        tvEventName = findViewById(R.id.tvEventName);
        tvEventDate = findViewById(R.id.tvEventDate);
        tvCountdown = findViewById(R.id.tvCountdown);

        if (currentUser != null) {
            String email = currentUser.getEmail();
            tvWelcome.setText("Welcome, " + (email != null ? email : "Organizer") + "!");

            // Fetch event data from Firebase Database
            eventRef = FirebaseDatabase.getInstance().getReference("events").child(currentUser.getUid());
            loadEventData();
        }

        // Setup feature buttons
        Button btnBudget = findViewById(R.id.btnBudget);
        Button btnWishes = findViewById(R.id.btnWishes);
        Button btnPhotos = findViewById(R.id.btnPhotos);
        Button btnAiConsultation = findViewById(R.id.btnAiConsultation);
        Button btnNavigate = findViewById(R.id.btnNavigate);
        Button btnLogout = findViewById(R.id.btnLogout);

        btnBudget.setOnClickListener(v -> {
            Intent intent = new Intent(MenuActivity.this, BudgetManagementActivity.class);
            if (currentUser != null) {
                intent.putExtra("ORGANIZER_UID", currentUser.getUid());
            }
            startActivity(intent);
        });

        btnWishes.setOnClickListener(v -> {
            Intent intent = new Intent(MenuActivity.this, WishesWallActivity.class);
            if (currentUser != null) {
                intent.putExtra("ORGANIZER_UID", currentUser.getUid());
                intent.putExtra("GUEST_NAME", currentUser.getEmail() != null ? currentUser.getEmail() : "Organizer");
            }
            startActivity(intent);
        });

        btnPhotos.setOnClickListener(v -> {
            Intent intent = new Intent(MenuActivity.this, PhotosVideosActivity.class);
            if (currentUser != null) {
                intent.putExtra("ORGANIZER_UID", currentUser.getUid());
                intent.putExtra("GUEST_NAME", currentUser.getEmail() != null ? currentUser.getEmail() : "Organizer");
            }
            startActivity(intent);
        });

        btnAiConsultation.setOnClickListener(v -> {
            Intent intent = new Intent(MenuActivity.this, AiConsultationActivity.class);
            startActivity(intent);
        });

        btnNavigate.setOnClickListener(v -> {
            if (eventLocation != null && !eventLocation.trim().isEmpty()) {
                Uri gmmIntentUri = Uri.parse("geo:0,0?q=" + Uri.encode(eventLocation));
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                mapIntent.setPackage("com.google.android.apps.maps");
                if (mapIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(mapIntent);
                } else {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(eventLocation)));
                    startActivity(browserIntent);
                }
            } else {
                Toast.makeText(MenuActivity.this, "Event location is not set", Toast.LENGTH_SHORT).show();
            }
        });

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(MenuActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void loadEventData() {
        eventRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String name = snapshot.child("eventName").getValue(String.class);
                    String dateStr = snapshot.child("eventDate").getValue(String.class);
                    String location = snapshot.child("eventLocation").getValue(String.class);

                    tvEventName.setText("Event Name: " + (name != null ? name : "Not Set"));
                    tvEventDate.setText("Event Date: " + (dateStr != null ? dateStr : "Not Set"));
                    eventLocation = location != null ? location : "";

                    if (dateStr != null && !dateStr.trim().isEmpty()) {
                        startCountdown(dateStr);
                    } else {
                        tvCountdown.setText("Countdown: Date not set");
                    }
                } else {
                    // No event saved -> Open EventCreationActivity
                    Intent intent = new Intent(MenuActivity.this, EventCreationActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(MenuActivity.this, "Failed to load event data: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startCountdown(String dateStr) {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        Date targetDate;
        try {
            targetDate = format.parse(dateStr);
        } catch (ParseException e) {
            SimpleDateFormat formatShort = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            try {
                targetDate = formatShort.parse(dateStr);
            } catch (ParseException ex) {
                tvCountdown.setText("Countdown: Invalid Date Format");
                return;
            }
        }

        if (targetDate == null) return;

        long millisInFuture = targetDate.getTime() - System.currentTimeMillis();

        if (millisInFuture <= 0) {
            tvCountdown.setText("Countdown: The event has started or passed!");
            return;
        }

        countDownTimer = new CountDownTimer(millisInFuture, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long days = millisUntilFinished / (1000 * 60 * 60 * 24);
                long hours = (millisUntilFinished / (1000 * 60 * 60)) % 24;
                long minutes = (millisUntilFinished / (1000 * 60)) % 60;
                long seconds = (millisUntilFinished / 1000) % 60;

                tvCountdown.setText(String.format(Locale.getDefault(), "Countdown: %d days, %02d:%02d:%02d", days, hours, minutes, seconds));
            }

            @Override
            public void onFinish() {
                tvCountdown.setText("Countdown: Event is happening now!");
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }
}
