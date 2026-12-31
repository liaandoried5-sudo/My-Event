package com.example.myevent;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * High School Project - AI Vendor Discovery & Consultation Activity
 * Connects to live Firebase Realtime Database for event details and remaining budget,
 * processes search queries via Gemini AI, and lets users add/edit vendors into budget expenses.
 */
public class AiConsultationActivity extends AppCompatActivity {

    // Set your Google AI Studio / Gemini API key here (Must start with "AIzaSy...")
    private static final String SEARCH_API_KEY = "";
    private static final String GEMINI_API_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=";

    private EditText etCategoryInput;
    private TextView tvEventType;
    private TextView tvRemainingBudget;
    private TextView tvSearchTips;
    private TextView tvApiStatus;
    private LinearLayout llVendorsContainer;

    private String organizerUid = "";
    private String realEventType = "טוען נתונים...";
    private double eventCreatedBudget = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_consultation);

        // Initialize UI components
        etCategoryInput = findViewById(R.id.etCategoryInput);
        tvEventType = findViewById(R.id.tvEventType);
        tvRemainingBudget = findViewById(R.id.tvRemainingBudget);
        tvSearchTips = findViewById(R.id.tvSearchTips);
        tvApiStatus = findViewById(R.id.tvApiStatus);
        llVendorsContainer = findViewById(R.id.llVendorsContainer);

        Button btnSendQuery = findViewById(R.id.btnSendQuery);
        Button btnBack = findViewById(R.id.btnBack);

        // Get organizer UID from Intent or FirebaseAuth
        organizerUid = getIntent().getStringExtra("ORGANIZER_UID");
        if (TextUtils.isEmpty(organizerUid)) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                organizerUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }
        }

        btnBack.setOnClickListener(v -> finish());
        btnSendQuery.setOnClickListener(v -> performVendorSearch());

        // Load real eventType and remainingBudget from Firebase
        loadRealEventAndBudgetData();

        // Display API setup status
        checkApiConfigurationStatus();
    }

    /**
     * Loads live eventType from events/<organizerUid> and remainingBudget from budgets/<organizerUid>.
     */
    private void loadRealEventAndBudgetData() {
        if (TextUtils.isEmpty(organizerUid)) {
            tvEventType.setText("סוג האירוע: לא מחובר");
            tvRemainingBudget.setText("תקציב נותר: ₪ 0.00");
            return;
        }

        // 1. Listen to events/<organizerUid> for eventName and initial budget
        DatabaseReference eventRef = FirebaseDatabase.getInstance().getReference("events").child(organizerUid);
        eventRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String eventName = snapshot.child("eventName").getValue(String.class);
                    if (!TextUtils.isEmpty(eventName)) {
                        realEventType = eventName;
                        tvEventType.setText("סוג האירוע: " + realEventType);
                    }
                    String budgetStr = snapshot.child("budget").getValue(String.class);
                    if (!TextUtils.isEmpty(budgetStr)) {
                        try {
                            eventCreatedBudget = Double.parseDouble(budgetStr);
                        } catch (Exception ignored) {
                        }
                    }
                } else {
                    realEventType = "אירוע כללי";
                    tvEventType.setText("סוג האירוע: אירוע כללי");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });

        // 2. Listen to budgets/<organizerUid> for totalBudget and calculate expenses sum
        DatabaseReference budgetRef = FirebaseDatabase.getInstance().getReference("budgets").child(organizerUid);
        budgetRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Double totalBudgetVal = snapshot.child("totalBudget").getValue(Double.class);
                double totalBudget = (totalBudgetVal != null && totalBudgetVal > 0) ? totalBudgetVal : eventCreatedBudget;

                double totalExpenses = 0.0;
                DataSnapshot expensesSnap = snapshot.child("expenses");
                if (expensesSnap.exists()) {
                    for (DataSnapshot child : expensesSnap.getChildren()) {
                        Double amount = child.child("amount").getValue(Double.class);
                        if (amount != null) {
                            totalExpenses += amount;
                        }
                    }
                }

                double remaining = totalBudget - totalExpenses;
                tvRemainingBudget.setText(String.format(Locale.getDefault(), "תקציב נותר: ₪ %,.2f", remaining));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });
    }

    /**
     * Checks if SEARCH_API_KEY is configured.
     */
    private void checkApiConfigurationStatus() {
        if (TextUtils.isEmpty(SEARCH_API_KEY)) {
            tvApiStatus.setVisibility(View.VISIBLE);
            tvApiStatus.setText("⚙️ הגדרת API: כדי להפעיל חיפוש ספקים בזמן אמת, יש להגדיר את המפתח בקוד במיקום:\nAiConsultationActivity.java -> SEARCH_API_KEY = \"...\"");
        } else if (!SEARCH_API_KEY.startsWith("AQ")) {
            tvApiStatus.setVisibility(View.VISIBLE);
            tvApiStatus.setText("⚠️ המפתח שהוזן אינו מפתח Gemini תקין. מפתחות Google Gemini מתחילים ב- AIzaSy...");
        } else {
            tvApiStatus.setVisibility(View.GONE);
        }
    }

    /**
     * Triggered when tapping Send. Conducts AI search or shows setup dialog.
     */
    private void performVendorSearch() {
        String categoryQuery = etCategoryInput.getText().toString().trim();
        if (TextUtils.isEmpty(categoryQuery)) {
            etCategoryInput.setError("נא להזין קטגוריה או שאלה");
            Toast.makeText(this, "נא להזין קטגוריית ספק או שאלה", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(SEARCH_API_KEY)) {
            showApiSetupDialog();
            return;
        }

        tvSearchTips.setText("🔎 מחפש ספקים בזמן אמת באמצעות AI עבור: " + categoryQuery + "...");
        llVendorsContainer.removeAllViews();

        new Thread(() -> fetchVendorsFromGeminiApi(categoryQuery)).start();
    }

    /**
     * Displays a dialog explaining where to add the API key.
     */
    private void showApiSetupDialog() {
        new AlertDialog.Builder(this)
                .setTitle("הגדרת חיפוש AI וספקים")
                .setMessage("כדי לבצע חיפוש ספקים חי ולקבל תוצאות מאומתות בזמן אמת, יש להגדיר את מפתח ה-API בקוד:\n\n"
                        + "1. פתח את הקובץ: AiConsultationActivity.java\n"
                        + "2. עדכן את המשתנה: SEARCH_API_KEY = \"YOUR_GEMINI_API_KEY\"\n"
                        + "(מפתח Google AI Studio מתחיל ב-AIzaSy...)\n\n"
                        + "לאחר הגדרת המפתח, הקלד שאלה ולחץ שוב על 'שלח'.")
                .setPositiveButton("הבנתי", null)
                .show();
    }

    /**
     * Direct HTTP connection to Google Gemini API (generateContent) returning formatted JSON.
     */
    @WorkerThread
    private void fetchVendorsFromGeminiApi(String query) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        HttpURLConnection conn = null;

        try {
            URL url = new URL(GEMINI_API_ENDPOINT + SEARCH_API_KEY);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setDoOutput(true);
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(12000);

            String promptText = "You are an expert AI Event Consultation & Vendor Discovery assistant for an event named '" + realEventType + "'.\n"
                    + "The event manager asks: '" + query + "'.\n"
                    + "Return a valid JSON object matching this EXACT schema (do not include extra text or explanation):\n"
                    + "{\n"
                    + "  \"eventType\": \"" + realEventType + "\",\n"
                    + "  \"remainingBudget\": \"" + tvRemainingBudget.getText().toString() + "\",\n"
                    + "  \"searchTips\": \"Short practical advice for the user...\",\n"
                    + "  \"vendors\": [\n"
                    + "    {\n"
                    + "      \"name\": \"Vendor Name\",\n"
                    + "      \"category\": \"Vendor Category\",\n"
                    + "      \"location\": \"City/Region\",\n"
                    + "      \"priceRange\": \"₪1,500 - ₪3,000\",\n"
                    + "      \"rating\": \"4.8 ★\",\n"
                    + "      \"contactOrNotes\": \"Short description\",\n"
                    + "      \"fitsBudget\": true,\n"
                    + "      \"webUrl\": \"https://example.com\"\n"
                    + "    }\n"
                    + "  ]\n"
                    + "}\n"
                    + "Provide realistic recommended vendors in Israel. Ensure all text values are in Hebrew, but keep JSON field keys in English.";

            JSONObject requestBody = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject contentObj = new JSONObject();
            JSONArray parts = new JSONArray();
            JSONObject partObj = new JSONObject();

            partObj.put("text", promptText);
            parts.put(partObj);
            contentObj.put("parts", parts);
            contents.put(contentObj);
            requestBody.put("contents", contents);

            JSONObject generationConfig = new JSONObject();
            generationConfig.put("response_mime_type", "application/json");
            requestBody.put("generationConfig", generationConfig);

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = conn.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                br.close();

                // Extract generated text from Gemini response JSON
                JSONObject geminiResponse = new JSONObject(response.toString());
                JSONArray candidates = geminiResponse.getJSONArray("candidates");
                JSONObject firstCandidate = candidates.getJSONObject(0);
                JSONObject candidateContent = firstCandidate.getJSONObject("content");
                JSONArray candidateParts = candidateContent.getJSONArray("parts");
                String rawGeneratedText = candidateParts.getJSONObject(0).getString("text");

                String cleanJson = cleanJsonText(rawGeneratedText);
                mainHandler.post(() -> parseAndDisplayVendors(cleanJson));

            } else {
                String errorDetails = "";
                try {
                    if (conn.getErrorStream() != null) {
                        BufferedReader ebr = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                        StringBuilder errBuf = new StringBuilder();
                        String errLine;
                        while ((errLine = ebr.readLine()) != null) {
                            errBuf.append(errLine);
                        }
                        ebr.close();
                        JSONObject errJson = new JSONObject(errBuf.toString());
                        if (errJson.has("error")) {
                            JSONObject errObj = errJson.getJSONObject("error");
                            errorDetails = errObj.optString("message", "");
                        }
                    }
                } catch (Exception ignored) {
                }

                final String finalErr = "שגיאה בחיבור ל-AI (" + responseCode + ")" + (!errorDetails.isEmpty() ? ": " + errorDetails : ". נא לבדוק תקינות מפתח ה-API.");
                mainHandler.post(() -> {
                    tvSearchTips.setText(finalErr);
                    Toast.makeText(AiConsultationActivity.this, "שגיאה במפתח ה-API של Google", Toast.LENGTH_LONG).show();
                });
            }

        } catch (Exception e) {
            mainHandler.post(() -> {
                tvSearchTips.setText("שגיאת תקשורת בחיפוש ספקים. יש לבדוק חיבור לאינטרנט ותקינות מפתח ה-API.");
                Toast.makeText(AiConsultationActivity.this, "שגיאה בחיבור לרשת", Toast.LENGTH_SHORT).show();
            });
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Strips markdown code blocks (```json ... ```) if present in generated AI text.
     */
    private String cleanJsonText(String text) {
        if (text == null) return "";
        String cleaned = text.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned.trim();
    }

    /**
     * Parses vendor JSON response using org.json with safe try/catch.
     */
    private void parseAndDisplayVendors(String jsonString) {
        try {
            JSONObject root = new JSONObject(jsonString);

            String eventType = root.optString("eventType", realEventType);
            String remainingBudget = root.optString("remainingBudget", tvRemainingBudget.getText().toString());
            String searchTips = root.optString("searchTips", "אין טיפים זמינים");

            tvEventType.setText("סוג האירוע: " + eventType);
            tvRemainingBudget.setText("תקציב נותר: " + remainingBudget);
            tvSearchTips.setText("💡 טיפ לחיפוש: " + searchTips);

            llVendorsContainer.removeAllViews();

            JSONArray vendorsArray = root.getJSONArray("vendors");
            if (vendorsArray.length() == 0) {
                TextView tvEmpty = new TextView(this);
                tvEmpty.setText("לא נמצאו ספקים מתאימים עבור הקטגוריה שנבחרה.");
                tvEmpty.setTextSize(14);
                tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.gold));
                tvEmpty.setPadding(0, 16, 0, 16);
                llVendorsContainer.addView(tvEmpty);
                return;
            }

            for (int i = 0; i < vendorsArray.length(); i++) {
                JSONObject vendorObj = vendorsArray.getJSONObject(i);

                String name = vendorObj.optString("name", "ספק ללא שם");
                String category = vendorObj.optString("category", "כללי");
                String location = vendorObj.optString("location", "לא צוין");
                String priceRange = vendorObj.optString("priceRange", "-");
                String rating = vendorObj.optString("rating", "-");
                String contactOrNotes = vendorObj.optString("contactOrNotes", "");
                boolean fitsBudget = vendorObj.optBoolean("fitsBudget", true);
                String sourceUrl = vendorObj.optString("webUrl", vendorObj.optString("sourceUrl", vendorObj.optString("socialHandle", "")));

                createAndAddVendorCard(name, category, location, priceRange, rating, contactOrNotes, fitsBudget, sourceUrl);
            }

        } catch (JSONException e) {
            tvSearchTips.setText("שגיאה בפענוח תגובת ה-AI. תבנית ה-JSON אינה תקינה.");
            Toast.makeText(this, "שגיאה בפענוח הנתונים", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Builds vendor card with details, website link, and an "Add to Expenses" button.
     */
    private void createAndAddVendorCard(String name, String category, String location,
                                       String priceRange, String rating, String contactOrNotes,
                                       boolean fitsBudget, String sourceUrl) {

        LinearLayout cardLayout = new LinearLayout(this);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setBackgroundResource(R.drawable.bg_card);

        int paddingPx = dpToPx(16);
        cardLayout.setPadding(paddingPx, paddingPx, paddingPx, paddingPx);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dpToPx(12));
        cardLayout.setLayoutParams(cardParams);
        cardLayout.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // 1. Vendor Name
        TextView tvName = new TextView(this);
        tvName.setText(name);
        tvName.setTextSize(18);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        cardLayout.addView(tvName);

        // 2. Category & Location
        TextView tvCategoryLocation = new TextView(this);
        tvCategoryLocation.setText("🏷️ קטגוריה: " + category + " | 📍 מיקום: " + location);
        tvCategoryLocation.setTextSize(14);
        tvCategoryLocation.setTextColor(ContextCompat.getColor(this, R.color.gold));
        LinearLayout.LayoutParams catParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        catParams.setMargins(0, dpToPx(4), 0, 0);
        tvCategoryLocation.setLayoutParams(catParams);
        cardLayout.addView(tvCategoryLocation);

        // 3. Price & Rating
        TextView tvPriceRating = new TextView(this);
        tvPriceRating.setText("💰 מחיר: " + priceRange + " | ⭐ דירוג: " + rating);
        tvPriceRating.setTextSize(14);
        tvPriceRating.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        LinearLayout.LayoutParams priceParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        priceParams.setMargins(0, dpToPx(4), 0, 0);
        tvPriceRating.setLayoutParams(priceParams);
        cardLayout.addView(tvPriceRating);

        // 4. Contact / Notes
        if (!contactOrNotes.isEmpty()) {
            TextView tvNotes = new TextView(this);
            tvNotes.setText("📝 הערות: " + contactOrNotes);
            tvNotes.setTextSize(13);
            tvNotes.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
            LinearLayout.LayoutParams notesParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            notesParams.setMargins(0, dpToPx(4), 0, 0);
            tvNotes.setLayoutParams(notesParams);
            cardLayout.addView(tvNotes);
        }

        // 5. Source Web URL (if available)
        if (!TextUtils.isEmpty(sourceUrl)) {
            TextView tvWebUrl = new TextView(this);
            tvWebUrl.setText("🌐 קישור למקור: " + sourceUrl);
            tvWebUrl.setTextSize(13);
            tvWebUrl.setTextColor(Color.parseColor("#1E88E5"));
            LinearLayout.LayoutParams urlParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            urlParams.setMargins(0, dpToPx(4), 0, 0);
            tvWebUrl.setLayoutParams(urlParams);
            tvWebUrl.setOnClickListener(v -> {
                try {
                    String fullUrl = sourceUrl.startsWith("http") ? sourceUrl : "https://" + sourceUrl;
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl));
                    startActivity(browserIntent);
                } catch (Exception e) {
                    Toast.makeText(AiConsultationActivity.this, "לא ניתן לפתוח את הקישור", Toast.LENGTH_SHORT).show();
                }
            });
            cardLayout.addView(tvWebUrl);
        }

        // 6. Action Row: Budget Badge & Add to Expenses Button
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.setMargins(0, dpToPx(10), 0, 0);
        actionRow.setLayoutParams(rowParams);

        TextView tvBadge = new TextView(this);
        if (fitsBudget) {
            tvBadge.setText("✔ מתאים לתקציב");
            tvBadge.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            tvBadge.setText("✖ חורג מהתקציב");
            tvBadge.setTextColor(Color.parseColor("#C62828"));
        }
        tvBadge.setTextSize(13);
        tvBadge.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
        );
        tvBadge.setLayoutParams(badgeParams);
        actionRow.addView(tvBadge);

        // Add to Expenses Button
        AppCompatButton btnAddExpense = new AppCompatButton(this);
        btnAddExpense.setText("הוסף להוצאות");
        btnAddExpense.setTextSize(13);
        btnAddExpense.setTypeface(null, Typeface.BOLD);
        btnAddExpense.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        btnAddExpense.setBackgroundResource(R.drawable.bg_button_gold_pill);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                dpToPx(120),
                dpToPx(38)
        );
        btnAddExpense.setLayoutParams(btnParams);

        // Open confirm & edit dialog before saving to Firebase
        btnAddExpense.setOnClickListener(v -> showAddExpenseDialog(name, category, priceRange));
        actionRow.addView(btnAddExpense);

        cardLayout.addView(actionRow);
        llVendorsContainer.addView(cardLayout);
    }

    /**
     * Shows an edit/confirm dialog letting the user adjust the expense title and amount
     * before pushing to budgets/<organizerUid>/expenses.
     */
    private void showAddExpenseDialog(String vendorName, String category, String priceRange) {
        if (TextUtils.isEmpty(organizerUid)) {
            Toast.makeText(this, "שגיאה: מזהה מנהל האירוע לא נמצא", Toast.LENGTH_SHORT).show();
            return;
        }

        double defaultAmount = parseNumericCost(priceRange);
        String defaultTitle = vendorName + " (" + category + ")";

        // Create RTL layout for dialog input fields
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(16);
        container.setPadding(pad, pad, pad, pad);
        container.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView tvTitleLabel = new TextView(this);
        tvTitleLabel.setText("שם ההוצאה / ספק:");
        tvTitleLabel.setTextSize(14);
        tvTitleLabel.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        container.addView(tvTitleLabel);

        EditText etTitle = new EditText(this);
        etTitle.setText(defaultTitle);
        etTitle.setTextSize(14);
        etTitle.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        etTitle.setBackgroundResource(R.drawable.bg_input);
        etTitle.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10));
        container.addView(etTitle);

        TextView tvAmountLabel = new TextView(this);
        tvAmountLabel.setText("סכום ההוצאה (₪):");
        tvAmountLabel.setTextSize(14);
        tvAmountLabel.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        LinearLayout.LayoutParams amtMargin = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        amtMargin.setMargins(0, dpToPx(12), 0, 0);
        tvAmountLabel.setLayoutParams(amtMargin);
        container.addView(tvAmountLabel);

        EditText etAmount = new EditText(this);
        etAmount.setText(String.format(Locale.US, "%.2f", defaultAmount));
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etAmount.setTextSize(14);
        etAmount.setTextColor(ContextCompat.getColor(this, R.color.dark_brown));
        etAmount.setBackgroundResource(R.drawable.bg_input);
        etAmount.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10));
        container.addView(etAmount);

        new AlertDialog.Builder(this)
                .setTitle("אישור והוספת הוצאה")
                .setView(container)
                .setPositiveButton("אישור והוספה", (dialog, which) -> {
                    String titleInput = etTitle.getText().toString().trim();
                    String amountStr = etAmount.getText().toString().trim();

                    if (TextUtils.isEmpty(titleInput)) {
                        Toast.makeText(AiConsultationActivity.this, "נא להזין שם להוצאה", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double cost;
                    try {
                        cost = Double.parseDouble(amountStr);
                    } catch (Exception e) {
                        Toast.makeText(AiConsultationActivity.this, "סכום לא תקין", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (cost <= 0) {
                        Toast.makeText(AiConsultationActivity.this, "הסכום חייב להיות גדול מ-0", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    saveExpenseToFirebase(titleInput, cost);
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    /**
     * Pushes the confirmed expense object to budgets/<organizerUid>/expenses.
     */
    private void saveExpenseToFirebase(String title, double cost) {
        Map<String, Object> expenseMap = new HashMap<>();
        expenseMap.put("title", title);
        expenseMap.put("amount", cost);
        expenseMap.put("timestamp", System.currentTimeMillis());

        DatabaseReference expensesRef = FirebaseDatabase.getInstance()
                .getReference("budgets")
                .child(organizerUid)
                .child("expenses");

        expensesRef.push().setValue(expenseMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(AiConsultationActivity.this, "הספק בסך ₪" + cost + " נוסף בהצלחה לרשימת ההוצאות!", Toast.LENGTH_SHORT).show();
            } else {
                String errorMsg = task.getException() != null ? task.getException().getMessage() : "שגיאה בלתי צפויה";
                Toast.makeText(AiConsultationActivity.this, "נכשל בהוספת הוצאה: " + errorMsg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Helper to parse numeric cost from price range string.
     */
    private double parseNumericCost(String priceRange) {
        if (TextUtils.isEmpty(priceRange)) return 500.0;
        try {
            String cleaned = priceRange.replaceAll("[^0-9.]", "");
            if (!cleaned.isEmpty()) {
                return Double.parseDouble(cleaned);
            }
        } catch (Exception ignored) {
        }
        return 500.0;
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
