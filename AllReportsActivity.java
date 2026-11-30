package com.obbe.pigmyapp.activity;

import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.obbe.pigmyapp.R;

import com.obbe.pigmyapp.Utils;
import com.obbe.pigmyapp.adapter.AllReportsAdapter;
import com.obbe.pigmyapp.api.ApiService;
import com.obbe.pigmyapp.api.RetrofitClient;
import com.obbe.pigmyapp.databinding.ActivityAllReportsBinding;
import com.obbe.pigmyapp.model.AllReports;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AllReportsActivity extends AppCompatActivity {

    ActivityAllReportsBinding binding;
    private ApiService apiService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding=ActivityAllReportsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        apiService= RetrofitClient.getApiService();

        getAllReports();
    }

    private void getAllReports() {
        Utils.displayCustomDialog(AllReportsActivity.this);
        String date = Utils.getCurrentDate();
//        String date = "2025-04-10";
        Log.d("Date", date);
        Call<ResponseBody> call=apiService.overAllReports(date);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if(response.isSuccessful()){
                    Utils.dismissCustomDailog();
                    try {
                        String res=response.body().string();
                        Log.d("Reports", res);

                        JSONArray jsonArray = new JSONArray(res);

                        List<AllReports> reportList = new ArrayList<>();

                        for(int i = 0 ; i < jsonArray.length(); i++){
                            JSONObject reportObject = jsonArray.getJSONObject(i);

                            String accountNo= reportObject.getString("customer_id");
                            String date=reportObject.getString("date");
                            String time =reportObject.getString("time");
                            String amount=reportObject.getString("amount");
                            String location=reportObject.getString("location");
                            String transactionType=reportObject.getString("type");
                            String collectionType= reportObject.getString("collection_type");
                            String customer_name = reportObject.getString("customer_name");

                            AllReports allReports=new AllReports(accountNo, customer_name, date, time, amount, location, transactionType, collectionType);

                            reportList.add(allReports);
                        }
                        setDataInRecyclerView(reportList);


                    } catch (IOException | JSONException e) {
                        throw new RuntimeException(e);
                    }
                }else{
                    Utils.dismissCustomDailog();
                    Toast.makeText(AllReportsActivity.this, "No Reports Available for today.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Utils.dismissCustomDailog();
                Toast.makeText(AllReportsActivity.this, "Response Failed : "+ t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setDataInRecyclerView(List<AllReports> reportList) {
        RecyclerView recyclerView=binding.allReportsRecyclerView;
        LinearLayoutManager layoutManager = new LinearLayoutManager(AllReportsActivity.this);
        recyclerView.setLayoutManager(layoutManager);

        AllReportsAdapter adapter = new AllReportsAdapter(reportList);
        recyclerView.setAdapter(adapter);
        adapter.notifyDataSetChanged();
    }
}