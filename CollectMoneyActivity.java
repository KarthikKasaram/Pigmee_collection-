package com.obbe.pigmyapp.activity;

import android.Manifest;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;


import com.obbe.pigmyapp.R;
import com.obbe.pigmyapp.Utils;
import com.obbe.pigmyapp.api.ApiService;
import com.obbe.pigmyapp.api.RetrofitClient;
import com.obbe.pigmyapp.bluetooth.BTDeviceList2;
import com.obbe.pigmyapp.dao.CustomerDao;
import com.obbe.pigmyapp.database.CustomerDatabase;
import com.obbe.pigmyapp.databinding.ActivityCollectMoneyBinding;
import com.obbe.pigmyapp.model.CustomerData;
import com.obbe.pigmyapp.model.TransactionData;
import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import es.dmoral.toasty.Toasty;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CollectMoneyActivity extends AppCompatActivity {

    ActivityCollectMoneyBinding binding;
    private List<String> customerIds;
    private List<String> customerName;
    private AutoCompleteTextView accountNumber;
    private AutoCompleteTextView accountName;
    private ArrayAdapter<String> idAdapter;
    private ArrayAdapter<String> nameAdapter;
    private ApiService apiService;
    private List<String> addedNotesList = new ArrayList<>();
    private List<Map<String, Integer>> denominationsList = new ArrayList<>();
    private CustomerData customerData;
    private SharedPreferences sharedPreferences;

    private static BluetoothSocket btsocket;
    private static OutputStream btoutputstream;
    private static InputStream btinputstream;
    public static int LSBMAX_LINE_CHARS = 32;
    public static int MBMAX_LINE_CHARS = 16;
    public static int LSMAX_LINE_CHARS = 32;

    private String paymentType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCollectMoneyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        accountNumber = binding.accountNumber;
        accountName = binding.accountName;
        apiService = RetrofitClient.getApiService();

        setCurrencySpinner();

        customerIds = new ArrayList<>();
        idAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, customerIds);
        accountNumber.setAdapter(idAdapter);
        accountNumber.setThreshold(2);

        customerName = new ArrayList<>();
        nameAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, customerName);
        accountName.setAdapter(nameAdapter);
        accountName.setThreshold(2);

        fetchCustomerIds();
        fetchCustomerName();


        binding.btnSearchByAccountNum.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String accountNumb = accountNumber.getText().toString().trim();
                if (accountNumb.isEmpty()) {
                    Toast.makeText(CollectMoneyActivity.this, "Enter Account Number", Toast.LENGTH_SHORT).show();
                } else {
                    getCustomerData(accountNumb);
                }
            }
        });

        binding.btnSearchByAccountName.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String accName = accountName.getText().toString().trim();
                if (!accName.isEmpty()) {
                    // Fetch the customer ID using AsyncTask or Executors
                    getCustomerIdTask(accName);
                } else {
                    Toast.makeText(CollectMoneyActivity.this, "Please enter a valid account name", Toast.LENGTH_SHORT).show();
                }
            }
        });

        binding.btnAddNotes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                addNotes();
            }
        });

        binding.btnPrintBill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                prepareBill();
            }
        });

        binding.radioGroupPayment.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                if (checkedId == R.id.radioCash) {
                    binding.noteAmountLayout.setVisibility(View.VISIBLE);
                    binding.noteDenominationLayout.setVisibility(View.VISIBLE);
                    binding.noteSelectionLayout.setVisibility(View.VISIBLE);
                    binding.btnAddNotes.setVisibility(View.VISIBLE);
                } else {
                    binding.noteAmountLayout.setVisibility(View.GONE);
                    binding.noteDenominationLayout.setVisibility(View.GONE);
                    binding.noteSelectionLayout.setVisibility(View.GONE);
                    binding.btnAddNotes.setVisibility(View.GONE);
                }
            }
        });
    }

    private void showDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(CollectMoneyActivity.this);
        builder.setMessage("Generate Bill")
                .setCancelable(true)
                .setNegativeButton("No", (dialog, id) -> dialog.cancel())
                .setPositiveButton("Yes", (dialog, id) -> {
                    dialog.dismiss();
                    connect();
                });
        AlertDialog alertDialog = builder.create();
        alertDialog.show();
    }

    private void prepareBill() {
        if (!binding.radioCredit.isChecked() && !binding.radioDebit.isChecked()) {
            Toast.makeText(this, "Select Credit or Debit type.", Toast.LENGTH_SHORT).show();
        } else if (binding.amount.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "Enter amount.", Toast.LENGTH_SHORT).show();
        } else if (!binding.radioCash.isChecked() && !binding.radioBank.isChecked() && !binding.radioUpi.isChecked()) {
            Toast.makeText(this, "Select a payment method", Toast.LENGTH_SHORT).show();
        } else if (binding.radioCash.isChecked() && denominationsList.isEmpty()) {
            Toast.makeText(this, "Add notes", Toast.LENGTH_SHORT).show();
        } else {
            showDialog();
        }
    }

    private void sendBillToApi() {
        Utils.displayCustomDialog(CollectMoneyActivity.this);
        String customerId = customerData.getCode();
        String amount = binding.amount.getText().toString().trim();

        sharedPreferences = getSharedPreferences("LoginPrefs", MODE_PRIVATE);
        String id = sharedPreferences.getString("id", "");

        String date = Utils.getCurrentDate();
        String time = Utils.getCurrentTime();
        String location = customerData.getLocation();
        String transactionType = binding.radioCredit.isChecked() ? "credit" : "debit";

        // Create a new map to hold combined denominations
        Gson gson = new Gson();
        String jsonString = gson.toJson(denominationsList);

        if(binding.radioCash.isChecked()){
            paymentType="cash";
        } else if (binding.radioBank.isChecked()) {
            paymentType="bank";
        }else {
            paymentType="upi";
        }

        String collection_type= "pygmy";

        // Create the TransactionData object using the new denominations format
        TransactionData transactionData = new TransactionData(
                customerId,
                id,
                date,
                time,
                amount,
                location,
                transactionType,
                jsonString,
                paymentType,
                collection_type
        );

        Log.d("BillData", transactionData.toString());

        makeApiCall(transactionData);
    }


    private void makeApiCall(TransactionData transactionData) {

        Call<ResponseBody> call = apiService.sendBillToApi(transactionData);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(CollectMoneyActivity.this, "Success", Toast.LENGTH_SHORT).show();
                    printLs();
                } else {
                    Toast.makeText(CollectMoneyActivity.this, "Failed", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Toast.makeText(CollectMoneyActivity.this, "Failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addNotes() {
        String selectedNote = binding.currencySpinner.getSelectedItem().toString();
        String numberOfNotes = binding.numOfNotes.getText().toString();

        if (numberOfNotes.isEmpty()) {
            Toast.makeText(this, "Please enter the number of notes", Toast.LENGTH_SHORT).show();
            return;
        }

        int numNotes = Integer.parseInt(numberOfNotes);
        String noteValue = selectedNote.replace("Rs. ", ""); // Remove the "Rs." prefix

        // Add entry to the visual list for display
        String noteEntry = numNotes + " x " + noteValue;
        addedNotesList.add(noteEntry);

        // Add the denomination to the list in the format required for the API
        Map<String, Integer> denominationEntry = new HashMap<>();
        denominationEntry.put(noteValue, numNotes);
        denominationsList.add(denominationEntry);

        // Display the updated notes
        displayAddedNotes();

        // Clear the EditText for the next entry
        binding.numOfNotes.setText("");
    }

    private void displayAddedNotes() {
        StringBuilder displayText = new StringBuilder();
        for (int i = 0; i < addedNotesList.size(); i++) {
            displayText.append(addedNotesList.get(i));
            if (i < addedNotesList.size() - 1) {
                displayText.append(", ");
            }
        }
        binding.tvAddedNotes.setText(displayText.toString());
    }

    private void setCurrencySpinner() {
        Spinner currencySpinner = binding.currencySpinner;
        String[] currencyNotes = new String[]{"Rs. 10", "Rs. 20", "Rs. 50", "Rs. 100", "Rs. 200", "Rs. 500", "Rs. 2000"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, currencyNotes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        currencySpinner.setAdapter(adapter);


    }

    private void getCustomerIdTask(String accName) {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(CollectMoneyActivity.this);
            CustomerDao customerDao = db.customerDao();
            String customerId = customerDao.getCustomerIdByNameForPygmy(accName);

            runOnUiThread(() -> {
                if (customerId != null && !customerId.isEmpty()) {  // Added null check
                    getCustomerData(customerId);
                    // Perform other actions here
                } else {
                    Toast.makeText(CollectMoneyActivity.this, "Customer not found", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }


    private void fetchCustomerName() {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(CollectMoneyActivity.this);
            List<String> name = db.customerDao().getAllCustomerName();


            runOnUiThread(() -> {
                customerName.clear();
                customerName.addAll(name);
                nameAdapter.notifyDataSetChanged();
            });
        });
    }

    private void getCustomerData(String accountNumber) {
        Utils.displayCustomDialog(CollectMoneyActivity.this);
        Call<ResponseBody> call = apiService.getCustomerByCode(accountNumber);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    try {
                        String res = response.body().string();
                        JSONObject jsonObject = new JSONObject(res);
                        Log.d("Response", jsonObject.toString());

                        customerData = new CustomerData(
                                jsonObject.getString("id"),
                                jsonObject.getString("code"),
                                jsonObject.getString("name"),
                                jsonObject.getString("address"),
                                jsonObject.getString("phone"),
                                jsonObject.getString("location"),
                                jsonObject.getString("branch"),
                                jsonObject.getString("account_type"),
                                jsonObject.getString("id_proof"),
                                jsonObject.getString("savings"),
                                jsonObject.getString("committed"),
                                jsonObject.getString("loan_amount"),
                                jsonObject.getString("daily_amount"),
                                jsonObject.getString("status"),
                                jsonObject.getString("creation_date"),
                                jsonObject.getString("closure_date"),
                                jsonObject.getString("balance"),
                                jsonObject.getString("pending_loan_balance"),
                                jsonObject.getString("logs"),
                                jsonObject.getString("no_of_days_paid")
                        );

                        showCustomerData(customerData);

                    } catch (IOException | JSONException e) {
                        Utils.dismissCustomDailog();
                        Toast.makeText(CollectMoneyActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        throw new RuntimeException(e);
                    }
                } else {
                    Utils.dismissCustomDailog();
                    try {
                        // Get the error body as a JSON object and extract the error message
                        String errorBody = response.errorBody().string();
                        JSONObject jsonObject = new JSONObject(errorBody);
                        String errorMessage = jsonObject.optString("error", "Unknown error occurred");

                        // Show the error message in a Toast
                        Toast.makeText(CollectMoneyActivity.this, errorMessage, Toast.LENGTH_SHORT).show();

                    } catch (IOException | JSONException e) {
                        e.printStackTrace();
                        Toast.makeText(CollectMoneyActivity.this, "Error parsing error response", Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Utils.dismissCustomDailog();
                Toast.makeText(CollectMoneyActivity.this, "Api call Failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCustomerData(CustomerData customerData) {
        Utils.dismissCustomDailog();
        binding.customerDataCard.setVisibility(View.VISIBLE);
        binding.amountInputLayout.setVisibility(View.VISIBLE);

        TextView customerName = binding.tvCustomerName;
        TextView customerId = binding.tvCustomerId;
        TextView customerAddress = binding.tvCustomerAddress;
        TextView customerBalance = binding.tvCustomerBalance;

        customerName.setText("Name : " + customerData.getName());
        customerId.setText("Id : " + customerData.getCode());  // Assuming code is used as customer ID
        customerAddress.setText("Address : " + customerData.getAddress());
        customerBalance.setText("Pygmy Total : " + customerData.getCommitted());
    }

    private void fetchCustomerIds() {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(CollectMoneyActivity.this);
            List<String> ids = db.customerDao().getAllCustomerIds();


            runOnUiThread(() -> {
                customerIds.clear();
                customerIds.addAll(ids);
                idAdapter.notifyDataSetChanged();
            });
        });
    }

    protected void connect() {

        if (btsocket == null) {
            if (Build.VERSION.SDK_INT < 23) {
                Intent BTIntent = new Intent(getApplicationContext(), BTDeviceList2.class);
                this.startActivityForResult(BTIntent, BTDeviceList2.REQUEST_CONNECT_BT);
            } else {
                int permissioncheck = checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION");
                // permissioncheck += checkSelfPermission("Manifest.permission.ACCESS_COARSE_LOCATION");
                if (permissioncheck != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
                } else {
                    Intent BTIntent = new Intent(getApplicationContext(), BTDeviceList2.class);
                    this.startActivityForResult(BTIntent, BTDeviceList2.REQUEST_CONNECT_BT);
                }
            }
        } else {
            // Bluetooth socket is not null
            if (btsocket.isConnected()) {
                Log.d("TicketId4", "Bluetooth socket is already connected");
                try {
                    // Get output and input streams
                    OutputStream opstream = btsocket.getOutputStream();
                    InputStream inStream = btsocket.getInputStream();
                    btoutputstream = opstream;
                    btinputstream = inStream;

                    // Proceed with printing
                    sendBillToApi();
                } catch (IOException e) {
                    e.printStackTrace();
                    // Handle IOException
                }
            } else {
                Log.d("TicketId4", "Bluetooth socket is not connected");
                // Handle not connected scenario
                Intent BTIntent = new Intent(getApplicationContext(), BTDeviceList2.class);
                this.startActivityForResult(BTIntent, BTDeviceList2.REQUEST_CONNECT_BT);
            }
        }

    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        try {
            btsocket = BTDeviceList2.getSocket();
            if (btsocket != null) {
                sendBillToApi();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void printLs() {

        Log.d("TicketId4", "Printcalled");
//        Log.d("TicketId3", ticketId);

        int BMax = 0, Smax = 0, Imax = 0;
        byte[] nomalchar;
        byte[] bigchar;
        byte[] headr;
        byte[] cent;
        byte[] righ;
        BMax = LSBMAX_LINE_CHARS;
        Imax = MBMAX_LINE_CHARS;
        Smax = LSMAX_LINE_CHARS;
        nomalchar = new byte[]{0x1B, 0x21, 0X08};
        bigchar = new byte[]{0x1B, 0x21, 0X20};
        headr = new byte[]{0x1B, 0x21, 0X10};


        try {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            btoutputstream = btsocket.getOutputStream();

            Date today = new Date();
            DateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd");
            DateFormat timeFormatter = new SimpleDateFormat("hh:mm:ss");

            String todayStr = dateFormatter.format(today);
            String currentTimeStr = timeFormatter.format(today);


            // Retrieve Ticket ID from SharedPreferences
//            SharedPreferences sharedPreferences = getSharedPreferences("MyPrefs", MODE_PRIVATE);
//            String ticketId = sharedPreferences.getString("ticketId", "");

            /*HEADING START */
            String agency_name = "", agency_address1 = "", agency_address2 = "",agency_address3 = "",agency_address4 = "";

            agency_name = "SRI Finance";
            //agency_address1 = "Kalabairaveshvara badavane,";            agency_address2 = "gondibasavanahalli road,";
            agency_address3 = " madikeri";
          //  agency_address4 = "Bangalore, Karnataka, 560096";

            int no_of_days_paid= Integer.parseInt(customerData.getNo_of_days_paid());
            no_of_days_paid = no_of_days_paid+1;
            String agency_name_formatted_to_printer = format_string_to_center_for_printer(agency_name, BMax);
            //String agency_address1_formatted_to_printer = format_string_to_center_for_printer(agency_address1, Smax);
        // String agency_address2_formatted_to_printer = format_string_to_center_for_printer(agency_address2, Smax);
            String agency_address3_formatted_to_printer = format_string_to_center_for_printer(agency_address3, Smax);
             //String agency_address4_formatted_to_printer = format_string_to_center_for_printer(agency_address4, Smax);

            String paymentText = "PYGMY PAYMENT";
            String paymentT = "Payment Type : " + paymentType;
            String datedStr = "Date:" + todayStr + "      " + currentTimeStr;


            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
            SimpleDateFormat timeOutputFormat = new SimpleDateFormat("hh:mm:ss");

            String amount = binding.amount.getText().toString().trim();

            String customerName = "Name : " + customerData.getName();
            String accountNumber = "A/C No. : " + customerData.getCode();
            String type = binding.radioCredit.isChecked() ? "Receipt" : "Payment";
            String transactionType = "Transaction Type : " + type;
            String openDate = "Open Date : " + customerData.getCreationDate();

            double pigmyTotal = Double.parseDouble(customerData.getCommitted()); // Parse the committed value to double
            double rcvamount = Double.parseDouble(binding.amount.getText().toString().trim()); // Convert the entered amount to double

            double adjustedPigmyTotal;
            if (binding.radioCredit.isChecked()) {
                adjustedPigmyTotal = pigmyTotal + rcvamount; // Add amount if it's a Credit (Receipt)
            } else {
                adjustedPigmyTotal = pigmyTotal - rcvamount; // Subtract amount if it's a Payment
            }

            String balance = "Pygmy Total: " + adjustedPigmyTotal;
            String charges = "Received Amt. : " + amount;


            String totalAmount = "Total Amt. : " + amount;
            String noOfDaysPaid = "No. of Days Paid : " + no_of_days_paid;

            Log.d("Charge", charges);


            String paymentType_formatted_to_printer = format_string_for_print(paymentText, BMax);
            String datedStr_formatted_to_printer = format_string_for_print(datedStr, BMax);
            String paymentT_formatted_to_printer = format_string_for_print(paymentT, BMax);

            String customerName_formatted_to_printer = format_string_for_print(customerName, Smax);
            String accountNumber_formatted_to_printer = format_string_for_print(accountNumber, Smax);
            String transactionType_formatted_to_printer = format_string_for_print(transactionType, Smax);
            String openDate_formatted_to_printer = format_string_for_print(openDate, Smax);
            String balance_formatted_to_printer = format_string_for_print(balance, Smax);
            String no_of_days_paid_formatted_to_printer = format_string_for_print(noOfDaysPaid, Smax);
            String charges_formatted_to_printer1 = format_string_for_print(charges, Smax);

            String totalAmount_formatted_to_printer = format_string_for_print(totalAmount, Smax);



            String thank_you = "Thank you!!";
            String contact = "Contact number: 8431199388";
            String contact_formatted_to_printer = format_string_to_center_for_printer(contact, Smax);
            String thank_you_formatted_to_printer = format_string_to_center_for_printer(thank_you, Smax);
            String oi_text = "OI APPS";
            String oi_text_formatted_to_printer = format_string_to_center_for_printer(oi_text, Smax);

            String dashedLine_formatted_to_printer = format_dashed_line_for_printer(Smax);
            String blankLine_formatted_to_printer = format_blank_line_for_printer(Imax);

            btoutputstream.write(nomalchar, 0, nomalchar.length);
            // Bill Header Printer
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(headr, 0, headr.length);

            btoutputstream.write(agency_name_formatted_to_printer.getBytes(), 0, agency_name_formatted_to_printer.getBytes().length);
            btoutputstream.write(nomalchar, 0, nomalchar.length);
//            btoutputstream.write(agency_address1_formatted_to_printer.getBytes(), 0, agency_address1_formatted_to_printer.getBytes().length);
//            btoutputstream.write(agency_address2_formatted_to_printer.getBytes(), 0, agency_address2_formatted_to_printer.getBytes().length);
            btoutputstream.write(agency_address3_formatted_to_printer.getBytes(), 0, agency_address3_formatted_to_printer.getBytes().length);
           //  btoutputstream.write(agency_address4_formatted_to_printer.getBytes(), 0, agency_address4_formatted_to_printer.getBytes().length);
            btoutputstream.write(nomalchar, 0, nomalchar.length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
            btoutputstream.write(paymentType_formatted_to_printer.getBytes(), 0, paymentType_formatted_to_printer.getBytes().length);
            btoutputstream.write(datedStr_formatted_to_printer.getBytes(), 0, datedStr_formatted_to_printer.getBytes().length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);

            btoutputstream.write(customerName_formatted_to_printer.getBytes(), 0, customerName_formatted_to_printer.getBytes().length);
            btoutputstream.write(accountNumber_formatted_to_printer.getBytes(), 0, accountNumber_formatted_to_printer.getBytes().length);
            btoutputstream.write(transactionType_formatted_to_printer.getBytes(), 0, transactionType_formatted_to_printer.getBytes().length);
            btoutputstream.write(openDate_formatted_to_printer.getBytes(), 0, openDate_formatted_to_printer.getBytes().length);
            btoutputstream.write(balance_formatted_to_printer.getBytes(), 0, balance_formatted_to_printer.getBytes().length);
            btoutputstream.write(no_of_days_paid_formatted_to_printer.getBytes(), 0, no_of_days_paid_formatted_to_printer.getBytes().length);
            btoutputstream.write(charges_formatted_to_printer1.getBytes(), 0, charges_formatted_to_printer1.getBytes().length);
            btoutputstream.write(paymentT_formatted_to_printer.getBytes(), 0, paymentT_formatted_to_printer.getBytes().length);

            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
            btoutputstream.write(totalAmount_formatted_to_printer.getBytes(), 0, totalAmount_formatted_to_printer.getBytes().length);


//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
////            btoutputstream.write(qrCodeBytes);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//            //Printing Date n items
//            btoutputstream.write(bigchar, 0, bigchar.length);

            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//            btoutputstream.write(datedStr_formatted_to_printer.getBytes(), 0, datedStr_formatted_to_printer.getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);

//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//            btoutputstream.write(bigchar, 0, bigchar.length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);


            // Generate and resize QR code bitmap
//            Bitmap qrCodeBitmap = generateAndResizeQRCode(ticketId, 350, 350);
//            printPhoto(qrCodeBitmap, qrCodeBitmap.getWidth(), qrCodeBitmap.getHeight());

            btoutputstream.write(nomalchar, 0, nomalchar.length);
            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(contact_formatted_to_printer.getBytes(), 0, contact_formatted_to_printer.getBytes().length);
            btoutputstream.write(thank_you_formatted_to_printer.getBytes(), 0, thank_you_formatted_to_printer.getBytes().length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(oi_text_formatted_to_printer.getBytes(), 0, oi_text_formatted_to_printer.getBytes().length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);

            btoutputstream.flush();

            billSuccess();


        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void billSuccess() {
        Utils.dismissCustomDailog();

        binding.customerDataCard.setVisibility(View.GONE);
        binding.amountInputLayout.setVisibility(View.GONE);
        binding.amount.setText("");
        binding.radioGroup.clearCheck();
        denominationsList.clear();
        addedNotesList.clear();
        binding.tvAddedNotes.setText("");
        binding.accountName.setText("");
        binding.accountNumber.setText("");
        binding.currencySpinner.setSelection(0);
        binding.radioGroupPayment.clearCheck();

        Toasty.success(CollectMoneyActivity.this, "Generated Successfully!!", Toast.LENGTH_SHORT, true).show();
    }


    protected String format_string_to_center_for_printer(String printLine, int MAX_LINE_CHARS) {
        int lineCharCount = printLine.length();
        int leftOver = MAX_LINE_CHARS - lineCharCount;

        String retVal = "";
        if (leftOver > 0) {
            int startPadding = leftOver / 2;
            int endPadding = MAX_LINE_CHARS - startPadding - lineCharCount;
            for (int i = 0; i < startPadding; i++) {
                retVal += " ";
            }
            retVal += printLine;
            for (int j = 0; j < endPadding; j++) {
                retVal += " ";
            }
            return retVal;
        } else {
            retVal += printLine;

            return retVal;
        }

    }


    protected String format_string_for_print(String stringToPrint, int MAX_LINE_CHARS) {
        String retVal = "";
        int printCount = stringToPrint.length();
        if (printCount > MAX_LINE_CHARS) {
            double divider = Math.ceil(printCount / MAX_LINE_CHARS);
            int divInt = (int) divider;
            for (int i = 0; i < divInt; i++) {
                for (int j = 0; j < MAX_LINE_CHARS; j++) {
                    retVal += stringToPrint.charAt((MAX_LINE_CHARS * i) + j);
                }
            }
        } else {
            int leftOver = MAX_LINE_CHARS - printCount;
            retVal += stringToPrint;
            for (int i = 0; i < leftOver; i++) {
                retVal += " ";
            }
        }

        return retVal;
    }

    protected String format_dashed_line_for_printer(int MAX_LINE_CHARS) {
        String retVal = "";
        for (int i = 0; i < MAX_LINE_CHARS; i++) {
            retVal += "-";
        }

        return retVal;
    }

    protected String format_blank_line_for_printer(int MAX_LINE_CHARS) {
        String retVal = "";
        for (int i = 0; i < MAX_LINE_CHARS; i++) {
            retVal += " ";
        }

        return retVal;
    }

}