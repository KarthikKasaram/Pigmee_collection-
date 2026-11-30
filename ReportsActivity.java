package com.obbe.pigmyapp.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.obbe.pigmyapp.MainActivity;
import com.obbe.pigmyapp.R;
import com.obbe.pigmyapp.databinding.ActivityReportsBinding;

public class ReportsActivity extends AppCompatActivity {

    ActivityReportsBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding=ActivityReportsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnAllReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, AllReportsActivity.class);
                startActivity(intent);
            }
        });

        binding.btnCommittedReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, CommittedReportsActivity.class);
                startActivity(intent);
            }
        });

        binding.btnLoanReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, LoanCollectionReportActivity.class);
                startActivity(intent);
            }
        });

        binding.btnAccountReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, AccountReportTypeActivity.class);
                startActivity(intent);
            }
        });

        binding.btnDuplicateReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, DuplicateReportTypeActivity.class);
                startActivity(intent);
            }
        });

        binding.btnDailyReports.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent=new Intent(ReportsActivity.this, DailySummaryActivity.class);
                startActivity(intent);
            }
        });
    }
}