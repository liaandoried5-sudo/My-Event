package com.example.myevent;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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

public class BudgetManagementActivity extends AppCompatActivity {

    private TextView tvTotalBudget, tvTotalExpenses, tvRemainingBalance, tvBudgetWarning;
    private EditText etTotalBudget, etExpenseTitle, etExpenseAmount;
    private LinearLayout llExpensesContainer;

    private DatabaseReference budgetRef;
    private String organizerUid = "";
    private double currentTotalBudget = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget_management);

        tvTotalBudget = findViewById(R.id.tvTotalBudget);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);
        tvRemainingBalance = findViewById(R.id.tvRemainingBalance);
        tvBudgetWarning = findViewById(R.id.tvBudgetWarning);

        etTotalBudget = findViewById(R.id.etTotalBudget);
        etExpenseTitle = findViewById(R.id.etExpenseTitle);
        etExpenseAmount = findViewById(R.id.etExpenseAmount);

        llExpensesContainer = findViewById(R.id.llExpensesContainer);

        Button btnSetBudget = findViewById(R.id.btnSetBudget);
        Button btnAddExpense = findViewById(R.id.btnAddExpense);
        Button btnBack = findViewById(R.id.btnBack);

        // Get organizer UID from intent extra or current user
        organizerUid = getIntent().getStringExtra("ORGANIZER_UID");
        if (TextUtils.isEmpty(organizerUid)) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                organizerUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }
        }

        if (!TextUtils.isEmpty(organizerUid)) {
            budgetRef = FirebaseDatabase.getInstance().getReference("budgets").child(organizerUid);
            loadBudgetData();
        } else {
            Toast.makeText(this, "Error: Organizer account not found", Toast.LENGTH_SHORT).show();
        }

        btnSetBudget.setOnClickListener(v -> saveTotalBudget());
        btnAddExpense.setOnClickListener(v -> addExpense());
        btnBack.setOnClickListener(v -> finish());
    }

    private void saveTotalBudget() {
        String input = etTotalBudget.getText().toString().trim();
        if (TextUtils.isEmpty(input)) {
            etTotalBudget.setError("Please enter total budget amount");
            Toast.makeText(this, "Please enter budget amount", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            etTotalBudget.setError("Invalid budget number");
            Toast.makeText(this, "Please enter a valid number", Toast.LENGTH_SHORT).show();
            return;
        }

        if (amount <= 0) {
            etTotalBudget.setError("Budget must be greater than 0");
            Toast.makeText(this, "Budget must be greater than 0", Toast.LENGTH_SHORT).show();
            return;
        }

        if (budgetRef == null) {
            Toast.makeText(this, "Database reference not available", Toast.LENGTH_SHORT).show();
            return;
        }

        budgetRef.child("totalBudget").setValue(amount).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(BudgetManagementActivity.this, "Total budget updated!", Toast.LENGTH_SHORT).show();
                etTotalBudget.setText("");
            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(BudgetManagementActivity.this, "Failed to update budget: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addExpense() {
        String title = etExpenseTitle.getText().toString().trim();
        String amountStr = etExpenseAmount.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etExpenseTitle.setError("Expense title / category is required");
            Toast.makeText(this, "Please enter expense title", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(amountStr)) {
            etExpenseAmount.setError("Expense amount is required");
            Toast.makeText(this, "Please enter expense amount", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            etExpenseAmount.setError("Invalid expense amount");
            Toast.makeText(this, "Please enter a valid expense number", Toast.LENGTH_SHORT).show();
            return;
        }

        if (amount <= 0) {
            etExpenseAmount.setError("Expense amount must be greater than 0");
            Toast.makeText(this, "Expense amount must be greater than 0", Toast.LENGTH_SHORT).show();
            return;
        }

        if (budgetRef == null) {
            Toast.makeText(this, "Database reference not available", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> expenseMap = new HashMap<>();
        expenseMap.put("title", title);
        expenseMap.put("amount", amount);
        expenseMap.put("timestamp", System.currentTimeMillis());

        budgetRef.child("expenses").push().setValue(expenseMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(BudgetManagementActivity.this, "Expense added!", Toast.LENGTH_SHORT).show();
                etExpenseTitle.setText("");
                etExpenseAmount.setText("");
            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(BudgetManagementActivity.this, "Failed to add expense: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadBudgetData() {
        budgetRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                llExpensesContainer.removeAllViews();

                // Load Total Budget
                Double budgetVal = snapshot.child("totalBudget").getValue(Double.class);
                currentTotalBudget = (budgetVal != null) ? budgetVal : 0.0;

                // Load Expenses List and sum total
                double sumExpenses = 0.0;
                DataSnapshot expensesSnap = snapshot.child("expenses");

                if (expensesSnap.exists()) {
                    for (DataSnapshot childSnapshot : expensesSnap.getChildren()) {
                        String key = childSnapshot.getKey();
                        String title = childSnapshot.child("title").getValue(String.class);
                        Double amount = childSnapshot.child("amount").getValue(Double.class);
                        Long timestamp = childSnapshot.child("timestamp").getValue(Long.class);

                        double cost = (amount != null) ? amount : 0.0;
                        sumExpenses += cost;

                        addExpenseCardToUI(key, title, cost, timestamp);
                    }
                } else {
                    TextView tvEmpty = new TextView(BudgetManagementActivity.this);
                    tvEmpty.setText("No expenses added yet.");
                    tvEmpty.setTextSize(14);
                    tvEmpty.setTextColor(getResources().getColor(R.color.gold));
                    tvEmpty.setPadding(8, 12, 8, 12);
                    tvEmpty.setTextAlignment(TextView.TEXT_ALIGNMENT_CENTER);
                    llExpensesContainer.addView(tvEmpty);
                }

                // Update UI Overview Text
                tvTotalBudget.setText(String.format(Locale.getDefault(), "Total Budget: $%.2f", currentTotalBudget));
                tvTotalExpenses.setText(String.format(Locale.getDefault(), "Total Expenses: $%.2f", sumExpenses));

                double remaining = currentTotalBudget - sumExpenses;
                tvRemainingBalance.setText(String.format(Locale.getDefault(), "Remaining Balance: $%.2f", remaining));

                // Set progress of the ring (percent = expenses * 100 / total budget, and 0 if the budget is 0)
                int percent = (currentTotalBudget > 0) ? (int) (sumExpenses * 100 / currentTotalBudget) : 0;
                if (percent > 100) percent = 100;
                ((ProgressBar) findViewById(R.id.pbDonut)).setProgress(percent);
                ((TextView) findViewById(R.id.tvBudgetPercent)).setText(percent + "%");

                // Check over budget status
                if (currentTotalBudget > 0 && sumExpenses > currentTotalBudget) {
                    double overAmount = sumExpenses - currentTotalBudget;
                    tvBudgetWarning.setText(String.format(Locale.getDefault(), "⚠️ Warning: You have exceeded your budget by $%.2f!", overAmount));
                    tvBudgetWarning.setVisibility(View.VISIBLE);
                } else {
                    tvBudgetWarning.setVisibility(View.GONE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(BudgetManagementActivity.this, "Failed to load budget data: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addExpenseCardToUI(String expenseKey, String title, double amount, Long timestamp) {
        LinearLayout cardLayout = new LinearLayout(this);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setBackgroundResource(R.drawable.bg_card);
        int paddingDp = (int) (12 * getResources().getDisplayMetrics().density);
        cardLayout.setPadding(paddingDp, paddingDp, paddingDp, paddingDp);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        int marginDp = (int) (8 * getResources().getDisplayMetrics().density);
        params.setMargins(0, 0, 0, marginDp);
        cardLayout.setLayoutParams(params);

        // Header Row (Title on left, Amount in gold on right, Trash icon on right)
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title != null ? title : "Untitled Expense");
        tvTitle.setTextSize(16);
        tvTitle.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
        tvTitle.setTextColor(getResources().getColor(R.color.dark_brown));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
        );
        tvTitle.setLayoutParams(titleParams);

        TextView tvAmount = new TextView(this);
        tvAmount.setText(String.format(Locale.getDefault(), "$%.2f", amount));
        tvAmount.setTextSize(16);
        tvAmount.setTypeface(null, android.graphics.Typeface.BOLD);
        tvAmount.setTextColor(getResources().getColor(R.color.gold));
        tvAmount.setPadding(0, 0, 12, 0);

        ImageButton btnDelete = new ImageButton(this);
        btnDelete.setImageResource(R.drawable.ic_trash);
        btnDelete.setBackgroundResource(android.R.color.transparent);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            btnDelete.setImageTintList(android.content.res.ColorStateList.valueOf(getResources().getColor(R.color.gold)));
        }
        int btnSize = (int) (32 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(btnSize, btnSize);
        btnDelete.setLayoutParams(btnParams);

        btnDelete.setOnClickListener(v -> {
            if (budgetRef != null && expenseKey != null) {
                budgetRef.child("expenses").child(expenseKey).removeValue().addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(BudgetManagementActivity.this, "Expense deleted", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        headerRow.addView(tvTitle);
        headerRow.addView(tvAmount);
        headerRow.addView(btnDelete);
        cardLayout.addView(headerRow);

        // Timestamp TextView (small light text)
        if (timestamp != null) {
            TextView tvTime = new TextView(this);
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            tvTime.setText(sdf.format(new Date(timestamp)));
            tvTime.setTextSize(12);
            tvTime.setTextColor(getResources().getColor(R.color.gold));
            cardLayout.addView(tvTime);
        }

        llExpensesContainer.addView(cardLayout);
    }
}
