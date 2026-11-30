package com.obbe.pigmyapp.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.obbe.pigmyapp.R;
import com.obbe.pigmyapp.databinding.ActivityAccountReportTypeBinding;

public class AccountReportTypeActivity extends AppCompatActivity {

    ActivityAccountReportTypeBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding= ActivityAccountReportTypeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.pygmyReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(AccountReportTypeActivity.this, AccountReportActivity.class);
                startActivity(intent);
            }
        });

        binding.loanReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(AccountReportTypeActivity.this, LoanAccountReportActivity.class);
                startActivity(intent);
            }
        });
    }
}