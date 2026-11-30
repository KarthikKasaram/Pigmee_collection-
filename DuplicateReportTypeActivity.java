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
import com.obbe.pigmyapp.databinding.ActivityDuplicateReportTypeBinding;

public class DuplicateReportTypeActivity extends AppCompatActivity {

    ActivityDuplicateReportTypeBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding= ActivityDuplicateReportTypeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.pigmyReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(DuplicateReportTypeActivity.this, DuplicateReportActivity.class);
                startActivity(intent);
            }
        });

        binding.loanReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(DuplicateReportTypeActivity.this, DuplicateLoanReportActivity.class);
                startActivity(intent);
            }
        });
    }
}