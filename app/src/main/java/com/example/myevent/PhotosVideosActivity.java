package com.example.myevent;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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

public class PhotosVideosActivity extends AppCompatActivity {

    private LinearLayout llMediaContainer;
    private DatabaseReference mediaRef;
    private String organizerUid = "";
    private String guestName = "";

    private ActivityResultLauncher<Intent> pickMediaLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photos_videos);

        llMediaContainer = findViewById(R.id.llMediaContainer);
        Button btnSelectMedia = findViewById(R.id.btnSelectMedia);
        Button btnBack = findViewById(R.id.btnBack);

        // Retrieve organizer UID and guest name from intent extras
        organizerUid = getIntent().getStringExtra("ORGANIZER_UID");
        guestName = getIntent().getStringExtra("GUEST_NAME");

        // Fallback to current authenticated user if organizerUid is not passed
        if (TextUtils.isEmpty(organizerUid)) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                organizerUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }
        }

        // Fallback for guest name / uploader name
        if (TextUtils.isEmpty(guestName)) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null && FirebaseAuth.getInstance().getCurrentUser().getEmail() != null) {
                guestName = FirebaseAuth.getInstance().getCurrentUser().getEmail();
            } else {
                guestName = "Guest";
            }
        }

        // Initialize ActivityResultLauncher for picking images or videos
        pickMediaLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Uri selectedUri = result.getData().getData();
                        if (selectedUri != null) {
                            try {
                                getContentResolver().takePersistableUriPermission(
                                        selectedUri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                );
                            } catch (Exception ignored) {
                            }
                            saveMediaToFirebase(selectedUri);
                        }
                    }
                }
        );

        if (!TextUtils.isEmpty(organizerUid)) {
            mediaRef = FirebaseDatabase.getInstance().getReference("photos_videos").child(organizerUid);
            loadMedia();
        } else {
            Toast.makeText(this, "Error: Event identifier not found", Toast.LENGTH_SHORT).show();
        }

        btnSelectMedia.setOnClickListener(v -> openMediaPicker());
        btnBack.setOnClickListener(v -> finish());
    }

    private void openMediaPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        String[] mimeTypes = {"image/*", "video/*"};
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        pickMediaLauncher.launch(intent);
    }

    private void saveMediaToFirebase(Uri uri) {
        if (mediaRef == null) {
            Toast.makeText(this, "Database reference not available", Toast.LENGTH_SHORT).show();
            return;
        }

        String mimeType = getContentResolver().getType(uri);
        String mediaType = (mimeType != null && mimeType.startsWith("video")) ? "video" : "photo";

        Map<String, Object> mediaMap = new HashMap<>();
        mediaMap.put("mediaUri", uri.toString());
        mediaMap.put("mediaType", mediaType);
        mediaMap.put("uploaderName", guestName);
        mediaMap.put("timestamp", System.currentTimeMillis());

        mediaRef.push().setValue(mediaMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(PhotosVideosActivity.this, "Media posted successfully!", Toast.LENGTH_SHORT).show();
            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(PhotosVideosActivity.this, "Failed to post media: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadMedia() {
        mediaRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                llMediaContainer.removeAllViews();

                if (snapshot.exists()) {
                    for (DataSnapshot childSnapshot : snapshot.getChildren()) {
                        String mediaUri = childSnapshot.child("mediaUri").getValue(String.class);
                        String mediaType = childSnapshot.child("mediaType").getValue(String.class);
                        String uploaderName = childSnapshot.child("uploaderName").getValue(String.class);
                        Long timestamp = childSnapshot.child("timestamp").getValue(Long.class);

                        addMediaCardToUI(mediaUri, mediaType, uploaderName, timestamp);
                    }
                } else {
                    TextView tvEmpty = new TextView(PhotosVideosActivity.this);
                    tvEmpty.setText("No photos or videos shared yet. Be the first to add one!");
                    tvEmpty.setTextSize(14);
                    tvEmpty.setTextColor(getResources().getColor(R.color.gold));
                    tvEmpty.setPadding(8, 16, 8, 16);
                    tvEmpty.setTextAlignment(TextView.TEXT_ALIGNMENT_CENTER);
                    llMediaContainer.addView(tvEmpty);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(PhotosVideosActivity.this, "Failed to load media: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addMediaCardToUI(String mediaUriStr, String mediaType, String uploaderName, Long timestamp) {
        LinearLayout cardLayout = new LinearLayout(this);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setBackgroundResource(R.drawable.bg_card);
        int paddingDp = (int) (12 * getResources().getDisplayMetrics().density);
        cardLayout.setPadding(paddingDp, paddingDp, paddingDp, paddingDp);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        int marginDp = (int) (12 * getResources().getDisplayMetrics().density);
        params.setMargins(0, 0, 0, marginDp);
        cardLayout.setLayoutParams(params);

        // Uploader Name (serif, not bold, dark brown)
        TextView tvUploader = new TextView(this);
        tvUploader.setText(uploaderName != null ? uploaderName : "Anonymous");
        tvUploader.setTextSize(16);
        tvUploader.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
        tvUploader.setTextColor(getResources().getColor(R.color.dark_brown));
        tvUploader.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);
        tvUploader.setPadding(0, 0, 0, 8);
        cardLayout.addView(tvUploader);

        // Media content display
        if (mediaUriStr != null && !mediaUriStr.isEmpty()) {
            Uri uri = Uri.parse(mediaUriStr);
            if ("video".equalsIgnoreCase(mediaType)) {
                VideoView videoView = new VideoView(this);
                LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (int) (220 * getResources().getDisplayMetrics().density)
                );
                videoParams.setMargins(0, 4, 0, 8);
                videoView.setLayoutParams(videoParams);
                videoView.setVideoURI(uri);

                MediaController mediaController = new MediaController(this);
                mediaController.setAnchorView(videoView);
                videoView.setMediaController(mediaController);
                videoView.seekTo(1); // Show initial frame thumbnail

                cardLayout.addView(videoView);
            } else {
                ImageView imageView = new ImageView(this);
                LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (int) (220 * getResources().getDisplayMetrics().density)
                );
                imageParams.setMargins(0, 4, 0, 8);
                imageView.setLayoutParams(imageParams);
                imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                imageView.setImageURI(uri);

                cardLayout.addView(imageView);
            }
        }

        // Timestamp
        if (timestamp != null) {
            TextView tvTime = new TextView(this);
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            tvTime.setText(sdf.format(new Date(timestamp)));
            tvTime.setTextSize(12);
            tvTime.setTextColor(getResources().getColor(R.color.gold));
            tvTime.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);
            tvTime.setPadding(0, 4, 0, 0);
            cardLayout.addView(tvTime);
        }

        llMediaContainer.addView(cardLayout);
    }
}
