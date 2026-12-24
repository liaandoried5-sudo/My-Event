package com.example.myevent;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class WishesWallActivity extends AppCompatActivity {

    private EditText etAuthorName, etWishMessage;
    private LinearLayout llWishesContainer;
    private DatabaseReference wishesRef;
    private String organizerUid = "";
    private String guestName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wishes_wall);

        etAuthorName = findViewById(R.id.etAuthorName);
        etWishMessage = findViewById(R.id.etWishMessage);
        Button btnSendWish = findViewById(R.id.btnSendWish);
        Button btnBack = findViewById(R.id.btnBack);
        llWishesContainer = findViewById(R.id.llWishesContainer);

        // Get organizer UID and guest name from intent extras
        organizerUid = getIntent().getStringExtra("ORGANIZER_UID");
        guestName = getIntent().getStringExtra("GUEST_NAME");

        // Fallback to current authenticated user if organizerUid is not passed
        if (TextUtils.isEmpty(organizerUid)) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                organizerUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }
        }

        // Pre-fill author name if available (from guest login or organizer profile)
        if (!TextUtils.isEmpty(guestName)) {
            etAuthorName.setText(guestName);
        } else if (FirebaseAuth.getInstance().getCurrentUser() != null && FirebaseAuth.getInstance().getCurrentUser().getEmail() != null) {
            etAuthorName.setText(FirebaseAuth.getInstance().getCurrentUser().getEmail());
        }

        if (!TextUtils.isEmpty(organizerUid)) {
            wishesRef = FirebaseDatabase.getInstance().getReference("wishes").child(organizerUid);
            loadWishes();
        } else {
            Toast.makeText(this, "Error: Event identifier not found", Toast.LENGTH_SHORT).show();
        }

        btnSendWish.setOnClickListener(v -> validateAndSendWish());
        btnBack.setOnClickListener(v -> finish());
    }

    private void validateAndSendWish() {
        String author = etAuthorName.getText().toString().trim();
        String message = etWishMessage.getText().toString().trim();

        // Validate author name
        if (TextUtils.isEmpty(author)) {
            etAuthorName.setError("Name / Author is required");
            Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate wish message
        if (TextUtils.isEmpty(message)) {
            etWishMessage.setError("Wish message is required");
            Toast.makeText(this, "Please write a wish message", Toast.LENGTH_SHORT).show();
            return;
        }

        if (wishesRef == null) {
            Toast.makeText(this, "Database reference not available", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create wish map
        Map<String, Object> wishMap = new HashMap<>();
        wishMap.put("author", author);
        wishMap.put("message", message);
        wishMap.put("timestamp", System.currentTimeMillis());

        // Push new wish to Firebase Realtime Database
        wishesRef.push().setValue(wishMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(WishesWallActivity.this, "Wish posted successfully!", Toast.LENGTH_SHORT).show();
                etWishMessage.setText(""); // Clear message input
            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(WishesWallActivity.this, "Failed to post wish: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadWishes() {
        wishesRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Clear existing views in container before reloading
                llWishesContainer.removeAllViews();

                if (snapshot.exists()) {
                    for (DataSnapshot childSnapshot : snapshot.getChildren()) {
                        String author = childSnapshot.child("author").getValue(String.class);
                        String message = childSnapshot.child("message").getValue(String.class);
                        Long timestamp = childSnapshot.child("timestamp").getValue(Long.class);

                        addWishCardToUI(author, message, timestamp);
                    }
                } else {
                    // Show empty state message
                    TextView tvEmpty = new TextView(WishesWallActivity.this);
                    tvEmpty.setText("No wishes yet. Be the first to leave a wish!");
                    tvEmpty.setTextSize(14);
                    tvEmpty.setTextColor(getResources().getColor(R.color.gold));
                    tvEmpty.setPadding(8, 16, 8, 16);
                    tvEmpty.setTextAlignment(TextView.TEXT_ALIGNMENT_CENTER);
                    llWishesContainer.addView(tvEmpty);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(WishesWallActivity.this, "Failed to load wishes: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addWishCardToUI(String author, String message, Long timestamp) {
        // Create a card-like layout for each wish
        LinearLayout cardLayout = new LinearLayout(this);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setBackgroundResource(R.drawable.bg_card);
        int paddingDp = (int) (16 * getResources().getDisplayMetrics().density);
        cardLayout.setPadding(paddingDp, paddingDp, paddingDp, paddingDp);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        int marginDp = (int) (12 * getResources().getDisplayMetrics().density);
        params.setMargins(0, 0, 0, marginDp);
        cardLayout.setLayoutParams(params);

        // Author TextView (name in serif, not bold, dark brown)
        TextView tvAuthor = new TextView(this);
        tvAuthor.setText(author != null ? author : "Anonymous");
        tvAuthor.setTextSize(16);
        tvAuthor.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
        tvAuthor.setTextColor(getResources().getColor(R.color.dark_brown));
        tvAuthor.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);

        // Message TextView (Hebrew wishes aligned correctly textAlignment="viewStart")
        TextView tvMessage = new TextView(this);
        tvMessage.setText(message != null ? message : "");
        tvMessage.setTextSize(15);
        tvMessage.setTextColor(getResources().getColor(R.color.dark_brown));
        tvMessage.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);
        tvMessage.setPadding(0, 6, 0, 8);

        // Timestamp TextView
        TextView tvTime = new TextView(this);
        if (timestamp != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            tvTime.setText(sdf.format(new Date(timestamp)));
            tvTime.setTextSize(12);
            tvTime.setTextColor(getResources().getColor(R.color.gold));
            tvTime.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);
        }

        cardLayout.addView(tvAuthor);
        cardLayout.addView(tvMessage);
        if (timestamp != null) {
            cardLayout.addView(tvTime);
        }

        llWishesContainer.addView(cardLayout);
    }
}
