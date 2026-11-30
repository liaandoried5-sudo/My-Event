package com.example.myevent;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class GuestEntryActivity extends AppCompatActivity {

    private EditText etEventCode, etGuestName;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guest_entry);

        mAuth = FirebaseAuth.getInstance();

        etEventCode = findViewById(R.id.etEventCode);
        etGuestName = findViewById(R.id.etGuestName);
        Button btnJoinEvent = findViewById(R.id.btnJoinEvent);

        btnJoinEvent.setOnClickListener(v -> validateAndJoinEvent());
    }

    private void validateAndJoinEvent() {
        String code = etEventCode.getText().toString().trim().toUpperCase();
        String name = etGuestName.getText().toString().trim();

        if (TextUtils.isEmpty(code)) {
            etEventCode.setError("Event code is required");
            Toast.makeText(this, "Please enter the event code", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(name)) {
            etGuestName.setError("Name is required");
            Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if event code exists in Firebase Realtime Database
        DatabaseReference codeRef = FirebaseDatabase.getInstance().getReference("eventCodes").child(code);
        codeRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String organizerUid = snapshot.getValue(String.class);
                    if (organizerUid != null) {
                        // Sign in anonymously with Firebase Auth so guest has a valid authenticated session
                        mAuth.signInAnonymously().addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                Toast.makeText(GuestEntryActivity.this, "Welcome, " + name + "!", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(GuestEntryActivity.this, GuestHomeActivity.class);
                                intent.putExtra("ORGANIZER_UID", organizerUid);
                                intent.putExtra("GUEST_NAME", name);
                                startActivity(intent);
                                finish();
                            } else {
                                String errorMsg = task.getException() != null ? task.getException().getMessage() : "Authentication error";
                                Toast.makeText(GuestEntryActivity.this, "Failed to join event: " + errorMsg, Toast.LENGTH_LONG).show();
                            }
                        });
                    } else {
                        Toast.makeText(GuestEntryActivity.this, "Invalid event code", Toast.LENGTH_LONG).show();
                    }
                } else {
                    Toast.makeText(GuestEntryActivity.this, "Event code not found. Please check and try again.", Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(GuestEntryActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}
