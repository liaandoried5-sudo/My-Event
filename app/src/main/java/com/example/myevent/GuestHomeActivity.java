package com.example.myevent;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GuestHomeActivity extends AppCompatActivity {

    private TextView tvEventName, tvEventDate, tvCountdown, tvGuestWelcome;
    private String eventLocation = "";
    private CountDownTimer countDownTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guest_home);

        tvGuestWelcome = findViewById(R.id.tvGuestWelcome);
        tvEventName = findViewById(R.id.tvEventName);
        tvEventDate = findViewById(R.id.tvEventDate);
        tvCountdown = findViewById(R.id.tvCountdown);

        String organizerUid = getIntent().getStringExtra("ORGANIZER_UID");
        String guestName = getIntent().getStringExtra("GUEST_NAME");

        if (guestName != null && !guestName.isEmpty()) {
            tvGuestWelcome.setText("Welcome, " + guestName + "!");
        }

        if (organizerUid != null && !organizerUid.isEmpty()) {
            DatabaseReference eventRef = FirebaseDatabase.getInstance().getReference("events").child(organizerUid);
            eventRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        String name = snapshot.child("eventName").getValue(String.class);
                        String dateStr = snapshot.child("eventDate").getValue(String.class);
                        String location = snapshot.child("eventLocation").getValue(String.class);

                        tvEventName.setText("Event Name: " + (name != null ? name : "My Event"));
                        tvEventDate.setText("Event Date: " + (dateStr != null ? dateStr : "TBD"));
                        eventLocation = location != null ? location : "";

                        if (dateStr != null && !dateStr.trim().isEmpty()) {
                            startCountdown(dateStr);
                        } else {
                            tvCountdown.setText("Countdown: Date not set");
                        }
                    } else {
                        Toast.makeText(GuestHomeActivity.this, "Event details not found", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Toast.makeText(GuestHomeActivity.this, "Error loading event: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }

        Button btnWishes = findViewById(R.id.btnWishes);
        Button btnPhotos = findViewById(R.id.btnPhotos);
        Button btnNavigate = findViewById(R.id.btnNavigate);
        Button btnExit = findViewById(R.id.btnExit);

        btnWishes.setOnClickListener(v -> {
            Intent intent = new Intent(GuestHomeActivity.this, WishesWallActivity.class);
            intent.putExtra("ORGANIZER_UID", organizerUid);
            intent.putExtra("GUEST_NAME", guestName);
            startActivity(intent);
        });

        btnPhotos.setOnClickListener(v -> {
            Intent intent = new Intent(GuestHomeActivity.this, PhotosVideosActivity.class);
            intent.putExtra("ORGANIZER_UID", organizerUid);
            intent.putExtra("GUEST_NAME", guestName);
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
                Toast.makeText(GuestHomeActivity.this, "Event location is not set", Toast.LENGTH_SHORT).show();
            }
        });

        btnExit.setOnClickListener(v -> {
            Intent intent = new Intent(GuestHomeActivity.this, LandingActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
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
