package com.example.myevent;

import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class EventCreationActivity extends AppCompatActivity {

    private EditText etEventName, etEventDate, etEventLocation, etGuestsCount, etBudget;
    private DatabaseReference eventRef, eventCodesRef;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_creation);

        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            Intent intent = new Intent(EventCreationActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        eventRef = FirebaseDatabase.getInstance().getReference("events").child(currentUser.getUid());
        eventCodesRef = FirebaseDatabase.getInstance().getReference("eventCodes");

        etEventName = findViewById(R.id.etEventName);
        etEventDate = findViewById(R.id.etEventDate);
        etEventLocation = findViewById(R.id.etEventLocation);
        etGuestsCount = findViewById(R.id.etGuestsCount);
        etBudget = findViewById(R.id.etBudget);
        Button btnSaveEvent = findViewById(R.id.btnSaveEvent);

        etEventDate.setOnClickListener(v -> showDatePickerDialog());

        btnSaveEvent.setOnClickListener(v -> validateAndGenerateCode());
    }

    private void showDatePickerDialog() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                EventCreationActivity.this,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    String dateStr = String.format(Locale.getDefault(), "%d-%02d-%02d 18:00", selectedYear, (selectedMonth + 1), selectedDay);
                    etEventDate.setText(dateStr);
                },
                year, month, day
        );
        datePickerDialog.show();
    }

    private void validateAndGenerateCode() {
        String name = etEventName.getText().toString().trim();
        String date = etEventDate.getText().toString().trim();
        String location = etEventLocation.getText().toString().trim();
        String guestsStr = etGuestsCount.getText().toString().trim();
        String budgetStr = etBudget.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            etEventName.setError("Event Name is required");
            return;
        }
        if (TextUtils.isEmpty(date)) {
            etEventDate.setError("Event Date is required");
            return;
        }
        if (TextUtils.isEmpty(location)) {
            etEventLocation.setError("Event Location is required");
            return;
        }
        if (TextUtils.isEmpty(guestsStr)) {
            etGuestsCount.setError("Number of Guests is required");
            return;
        }
        if (TextUtils.isEmpty(budgetStr)) {
            etBudget.setError("Budget is required");
            return;
        }

        generateUniqueCode(code -> saveEventToFirebase(name, date, location, guestsStr, budgetStr, code));
    }

    private void generateUniqueCode(OnCodeGeneratedListener listener) {
        String randomCode = UUID.randomUUID().toString().replaceAll("-", "").substring(0, 6).toUpperCase();
        eventCodesRef.child(randomCode).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    generateUniqueCode(listener);
                } else {
                    listener.onCodeGenerated(randomCode);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(EventCreationActivity.this, "Error generating code: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private interface OnCodeGeneratedListener {
        void onCodeGenerated(String code);
    }

    private void saveEventToFirebase(String name, String date, String location, String guests, String budget, String code) {
        Map<String, Object> eventMap = new HashMap<>();
        eventMap.put("eventName", name);
        eventMap.put("eventDate", date);
        eventMap.put("eventLocation", location);
        eventMap.put("guestsCount", guests);
        eventMap.put("budget", budget);
        eventMap.put("eventCode", code);

        eventRef.setValue(eventMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                eventCodesRef.child(code).setValue(currentUser.getUid()).addOnCompleteListener(codeTask -> {
                    if (codeTask.isSuccessful()) {
                        showSuccessDialog(code);
                    } else {
                        Toast.makeText(EventCreationActivity.this, "Failed to register event code", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(EventCreationActivity.this, "Failed to save event: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSuccessDialog(String code) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Event Created Successfully!");
        builder.setMessage("Your Unique Event Code is:\n\n" + code + "\n\nShare this code with your guests so they can join your event!");
        
        // Copy Code button copies code to clipboard
        builder.setPositiveButton("Copy Code", (dialog, which) -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Event Code", code);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(EventCreationActivity.this, "Event code copied to clipboard!", Toast.LENGTH_SHORT).show();
            navigateToMenu();
        });

        // Share Code button opens share sheet to send code via WhatsApp, SMS, etc.
        builder.setNeutralButton("Share Code", (dialog, which) -> {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Join My Event");
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Hey! Join my event using this unique code on My Event app: " + code);
            startActivity(Intent.createChooser(shareIntent, "Share Event Code via"));
        });

        // Continue button proceeds to MenuActivity
        builder.setNegativeButton("Continue", (dialog, which) -> navigateToMenu());
        builder.setCancelable(false);
        builder.show();
    }

    private void navigateToMenu() {
        Intent intent = new Intent(EventCreationActivity.this, MenuActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
