package com.obbe.pigmyapp.activity;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.obbe.pigmyapp.MainActivity;
import com.obbe.pigmyapp.Utils;
import com.obbe.pigmyapp.api.ApiService;
import com.obbe.pigmyapp.api.RetrofitClient;
import com.obbe.pigmyapp.dao.CustomerDao;
import com.obbe.pigmyapp.database.CustomerDatabase;
import com.obbe.pigmyapp.databinding.ActivityLoginBinding;
import com.obbe.pigmyapp.model.CustomerModel;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    ActivityLoginBinding binding;
    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding= ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        apiService= RetrofitClient.getApiService();

        binding.btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String username =binding.etUsername.getText().toString().trim();
                String password =binding.etPassword.getText().toString().trim();

                if(username.isEmpty() || password.isEmpty()){
                    Toast.makeText(LoginActivity.this, "Enter Login Details", Toast.LENGTH_SHORT).show();
                }
                else {
                    login(username, password);
                }
            }
        });
    }

    private void login(String username, String password) {
        Utils.displayCustomDialog(LoginActivity.this);
        Call<ResponseBody> call = apiService.login(username, password);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    try {
                        // Handle the successful login response here
                        JSONObject jsonObject = new JSONObject(response.body().string());

                        String id = jsonObject.optString("id", "");
                        String user = jsonObject.optString("user", "");
                        SharedPreferences sharedPreferences=getSharedPreferences("LoginPrefs", MODE_PRIVATE);
                        SharedPreferences.Editor editor=sharedPreferences.edit();
                        editor.putString("id", id);
                        editor.putString("user", user);
                        editor.apply();
                        
                        getCustomerData();


                    } catch (JSONException | IOException e) {
                        e.printStackTrace();
                        Utils.dismissCustomDailog();
                        Toast.makeText(LoginActivity.this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // Handle the error case
                    Utils.dismissCustomDailog();
                    try {
                        // Get the error body as a JSON object and extract the error message
                        String errorBody = response.errorBody().string();
                        JSONObject jsonObject = new JSONObject(errorBody);
                        String errorMessage = jsonObject.optString("error", "Unknown error occurred");

                        // Show the error message in a Toast
                        Toast.makeText(LoginActivity.this, errorMessage, Toast.LENGTH_SHORT).show();

                    } catch (IOException | JSONException e) {
                        e.printStackTrace();
                        Toast.makeText(LoginActivity.this, "Error parsing error response", Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                // Handle network failures, timeouts, etc.
                Utils.dismissCustomDailog();
                Toast.makeText(LoginActivity.this, "Login Api Call Failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void getCustomerData() {
        Call<ResponseBody> call = apiService.getAllCustomers();
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    try {
                        String res = response.body().string();

                        JSONArray jsonArray = new JSONArray(res);

                        // Prepare a list to hold CustomerModel objects
                        List<CustomerModel> customerList = new ArrayList<>();

                        // Iterate through the JSON array and extract code and name
                        for (int i = 0; i < jsonArray.length(); i++) {
                            JSONObject jsonObject = jsonArray.getJSONObject(i);
                            String code = jsonObject.getString("code");
                            String name = jsonObject.getString("name");
                            String account_type = jsonObject.getString("account_type");
                            // Create a CustomerModel object and add it to the list
                            CustomerModel customer = new CustomerModel(code, name, account_type);
                            customerList.add(customer);
                        }

                        // Insert customers into the database using Executors
                        insertCustomers(customerList);

                    } catch (IOException | JSONException e) {
                        e.printStackTrace();
                        Utils.dismissCustomDailog();
                        Toast.makeText(LoginActivity.this, "Error parsing response : " +e, Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Utils.dismissCustomDailog();
                    Toast.makeText(LoginActivity.this, "Get all customer API response failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Utils.dismissCustomDailog();
                Toast.makeText(LoginActivity.this, "Get all customer API call failed : " +t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Method to insert customers into the database using Executors
    private void insertCustomers(List<CustomerModel> customerList) {
        Utils.dismissCustomDailog();
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(LoginActivity.this);
            CustomerDao customerDao = db.customerDao();
            for (CustomerModel customer : customerList) {
                customerDao.insert(customer);
            }
            runOnUiThread(() -> {
                Toast.makeText(LoginActivity.this, "Login Successful", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            });
        });
    }
}