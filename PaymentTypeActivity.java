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
import com.obbe.pigmyapp.databinding.ActivityPaymentTypeBinding;

public class PaymentTypeActivity extends AppCompatActivity {

    ActivityPaymentTypeBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPaymentTypeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.pigmyPayment.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(PaymentTypeActivity.this, CollectMoneyActivity.class);
                startActivity(intent);
            }
        });

        binding.loanPayment.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(PaymentTypeActivity.this, LoanCollectionActivity.class);
                startActivity(intent);
            }
        });
    }
}