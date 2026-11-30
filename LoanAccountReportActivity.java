package com.obbe.pigmyapp.activity;

import android.Manifest;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.obbe.pigmyapp.Utils;
import com.obbe.pigmyapp.api.ApiService;
import com.obbe.pigmyapp.api.RetrofitClient;
import com.obbe.pigmyapp.bluetooth.BTDeviceList2;
import com.obbe.pigmyapp.dao.CustomerDao;
import com.obbe.pigmyapp.database.CustomerDatabase;
import com.obbe.pigmyapp.databinding.ActivityLoanAccountReportBinding;
import com.obbe.pigmyapp.model.CustomerData;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executors;

import es.dmoral.toasty.Toasty;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoanAccountReportActivity extends AppCompatActivity {

    ActivityLoanAccountReportBinding binding;
    private AutoCompleteTextView accountNumber;
    private AutoCompleteTextView accountName;
    private List<String> customerIds;
    private List<String> customerName;
    private ArrayAdapter<String> idAdapter;
    private ArrayAdapter<String> nameAdapter;
    private ApiService apiService;
    private CustomerData customerData;

    private static BluetoothSocket btsocket;
    private static OutputStream btoutputstream;
    private static InputStream btinputstream;
    public static int LSBMAX_LINE_CHARS = 32;
    public static int MBMAX_LINE_CHARS = 16;
    public static int LSMAX_LINE_CHARS = 32;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding=ActivityLoanAccountReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        apiService = RetrofitClient.getApiService();

        accountNumber = binding.accountNumber;
        accountName = binding.accountName;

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
                    Toast.makeText(LoanAccountReportActivity.this, "Enter Account Number", Toast.LENGTH_SHORT).show();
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
                    Toast.makeText(LoanAccountReportActivity.this, "Please enter a valid account name", Toast.LENGTH_SHORT).show();
                }
            }
        });
        binding.btnPrintCommittedReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showDialog();
            }
        });
    }

    private void showDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(LoanAccountReportActivity.this);
        builder.setMessage("Generate Report")
                .setCancelable(true)
                .setNegativeButton("No", (dialog, id) -> dialog.cancel())
                .setPositiveButton("Yes", (dialog, id) -> {
                    dialog.dismiss();
                    connect();
                });
        AlertDialog alertDialog = builder.create();
        alertDialog.show();
    }

    private void fetchCustomerIds() {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(LoanAccountReportActivity.this);
            List<String> ids = db.customerDao().getAllLoanCustomerIds();


            runOnUiThread(() -> {
                customerIds.clear();
                customerIds.addAll(ids);
                idAdapter.notifyDataSetChanged();
            });
        });
    }

    private void fetchCustomerName() {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(LoanAccountReportActivity.this);
            List<String> name = db.customerDao().getAllLoanCustomerName();


            runOnUiThread(() -> {
                customerName.clear();
                customerName.addAll(name);
                nameAdapter.notifyDataSetChanged();
            });
        });
    }

    private void getCustomerIdTask(String accName) {
        Executors.newSingleThreadExecutor().execute(() -> {
            CustomerDatabase db = CustomerDatabase.getInstance(LoanAccountReportActivity.this);
            CustomerDao customerDao = db.customerDao();
            String customerId = customerDao.getCustomerIdByNameForLoan(accName);

            runOnUiThread(() -> {
                if (customerId != null && !customerId.isEmpty()) {  // Added null check
                    getCustomerData(customerId);
                    // Perform other actions here
                } else {
                    Toast.makeText(LoanAccountReportActivity.this, "Customer not found", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void getCustomerData(String accountNumber) {
        Utils.displayCustomDialog(LoanAccountReportActivity.this);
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
                        Toast.makeText(LoanAccountReportActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
                        Toast.makeText(LoanAccountReportActivity.this, errorMessage, Toast.LENGTH_SHORT).show();

                    } catch (IOException | JSONException e) {
                        e.printStackTrace();
                        Toast.makeText(LoanAccountReportActivity.this, "Error parsing error response", Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Utils.dismissCustomDailog();
                Toast.makeText(LoanAccountReportActivity.this, "Api call Failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCustomerData(CustomerData customerData) {
        Utils.dismissCustomDailog();
        binding.customerDataCard.setVisibility(View.VISIBLE);
        binding.headingText.setVisibility(View.VISIBLE);
        binding.btnPrintCommittedReport.setVisibility(View.VISIBLE);

        TextView customerName = binding.tvCustomerName;
        TextView customerId = binding.tvCustomerId;
        TextView customerAddress = binding.tvCustomerAddress;
        TextView customerBalance = binding.tvCustomerBalance;

        customerName.setText("Name : " + customerData.getName());
        customerId.setText("Account No. : " + customerData.getCode());
        customerAddress.setText("Address : " + customerData.getAddress());
        if (customerData.getAccount_type().equals("loan")) {
            customerBalance.setText("Pending Loan Balance : " + customerData.getPending_loan_balance());
        } else {
            customerBalance.setText("Committed Balance : " + customerData.getBalance());
        }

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
                    printLs();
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
                printLs();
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
            DateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
            DateFormat Tformatter = new SimpleDateFormat("hh:mm:ss");
            String todayStr = formatter.format(today);

            SimpleDateFormat timeFormatter = new SimpleDateFormat("hh:mm:00");
            String formattedTime = timeFormatter.format(new Date());

            // Retrieve Ticket ID from SharedPreferences
//            SharedPreferences sharedPreferences = getSharedPreferences("MyPrefs", MODE_PRIVATE);
//            String ticketId = sharedPreferences.getString("ticketId", "");

            /*HEADING START */
            String agency_name = "", agency_address1 = "", agency_address2 = "",agency_address3 = "",agency_address4 = "";

            agency_name = "SRI Finance";
            //agency_address1 = "Kalabairaveshvara badavane,";            agency_address2 = "gondibasavanahalli road,";
            agency_address3 = " madikeri";
           // agency_address4 = "Bangalore, Karnataka, 560096";

            String agency_name_formatted_to_printer = format_string_to_center_for_printer(agency_name, BMax);
            //String agency_address1_formatted_to_printer = format_string_to_center_for_printer(agency_address1, Smax);
        // String agency_address2_formatted_to_printer = format_string_to_center_for_printer(agency_address2, Smax);
            String agency_address3_formatted_to_printer = format_string_to_center_for_printer(agency_address3, Smax);
             //String agency_address4_formatted_to_printer = format_string_to_center_for_printer(agency_address4, Smax);

            String committedText = "ACCOUNT REPORT";
            String datedStr = "Date:" + todayStr;


            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
            SimpleDateFormat timeOutputFormat = new SimpleDateFormat("hh:mm:ss");


            String customerName = "Name : " + customerData.getName();
            String accountNumber = "A/C No. : " + customerData.getCode();
            String openDate = "Open Date : " + customerData.getCreationDate();
            String location = "Location : " + customerData.getLocation();
            String balance = "Pygmy Balance : " + customerData.getCommitted();
            int no_of_days_paid = Integer.parseInt(customerData.getNo_of_days_paid());
            double pending_loan_balance = Double.parseDouble(customerData.getPending_loan_balance());
            double loan_amount = Double.parseDouble(customerData.getLoan_amount());
            double daily_amount = Double.parseDouble(customerData.getDaily_amount());

            String loanAmount = "Loan Amt. : " + loan_amount;
            String dailyLoanAmount = "Daily Loan Amt. : " + daily_amount;
            String pendingLoanAmount = "Pending Loan Amt. : " + pending_loan_balance;
            String noOfDaysPaid = "No. of Days Paid : " + no_of_days_paid;

            String committedReport_formatted_to_printer = format_string_for_print(committedText, BMax);
            String datedStr_formatted_to_printer = format_string_for_print(datedStr, BMax);

            String customerName_formatted_to_printer = format_string_for_print(customerName, Smax);
            String accountNumber_formatted_to_printer = format_string_for_print(accountNumber, Smax);
            String openDate_formatted_to_printer = format_string_for_print(openDate, Smax);
            String location_formatted_to_printer = format_string_for_print(location, Smax);
            String balance_formatted_to_printer = format_string_for_print(balance, Smax);
            String loan_amount_formatted_to_printer = format_string_for_print(loanAmount, Smax);
            String daily_loan_amount_formatted_to_printer = format_string_for_print(dailyLoanAmount, Smax);
            String pending_loan_amount_formatted_to_printer = format_string_for_print(pendingLoanAmount, Smax);
            String no_of_days_paid_formatted_to_printer = format_string_for_print(noOfDaysPaid, Smax);

            String contact = "Contact number: 8431199388";
            String contact_formatted_to_printer = format_string_to_center_for_printer(contact, Smax);
            String thank_you = "Thank you!!";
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
                 // String agency_address1_formatted_to_printer = format_string_to_center_for_printer(agency_address1, Smax);
          //  String agency_address2_formatted_to_printer = format_string_to_center_for_printer(agency_address2, Smax);
            btoutputstream.write(agency_address3_formatted_to_printer.getBytes(), 0, agency_address3_formatted_to_printer.getBytes().length);
           //  btoutputstream.write(agency_address4_formatted_to_printer.getBytes(), 0, agency_address4_formatted_to_printer.getBytes().length);
            btoutputstream.write(nomalchar, 0, nomalchar.length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
            btoutputstream.write(committedReport_formatted_to_printer.getBytes(), 0, committedReport_formatted_to_printer.getBytes().length);
            btoutputstream.write(datedStr_formatted_to_printer.getBytes(), 0, datedStr_formatted_to_printer.getBytes().length);
            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);

            btoutputstream.write(customerName_formatted_to_printer.getBytes(), 0, customerName_formatted_to_printer.getBytes().length);
            btoutputstream.write(accountNumber_formatted_to_printer.getBytes(), 0, accountNumber_formatted_to_printer.getBytes().length);
            btoutputstream.write(location_formatted_to_printer.getBytes(), 0, location_formatted_to_printer.getBytes().length);
            btoutputstream.write(openDate_formatted_to_printer.getBytes(), 0, openDate_formatted_to_printer.getBytes().length);

            if (customerData.getAccount_type().equals("loan")) {
                btoutputstream.write(loan_amount_formatted_to_printer.getBytes(), 0, loan_amount_formatted_to_printer.getBytes().length);
                btoutputstream.write(daily_loan_amount_formatted_to_printer.getBytes(), 0, daily_loan_amount_formatted_to_printer.getBytes().length);
                btoutputstream.write(pending_loan_amount_formatted_to_printer.getBytes(), 0, pending_loan_amount_formatted_to_printer.getBytes().length);
                btoutputstream.write(no_of_days_paid_formatted_to_printer.getBytes(), 0, no_of_days_paid_formatted_to_printer.getBytes().length);
            } else {
                btoutputstream.write(balance_formatted_to_printer.getBytes(), 0, balance_formatted_to_printer.getBytes().length);
            }
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);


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

//            btoutputstream.write(nomalchar, 0, nomalchar.length);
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
        binding.headingText.setVisibility(View.GONE);
        binding.btnPrintCommittedReport.setVisibility(View.GONE);
        binding.accountName.setText("");
        binding.accountNumber.setText("");

        Toasty.success(LoanAccountReportActivity.this, "Generated Successfully!!", Toast.LENGTH_SHORT, true).show();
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