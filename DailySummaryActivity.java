package com.obbe.pigmyapp.activity;

import android.Manifest;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.obbe.pigmyapp.R;
import com.obbe.pigmyapp.Utils;
import com.obbe.pigmyapp.adapter.DailySummaryReportAdapter;
import com.obbe.pigmyapp.api.ApiService;
import com.obbe.pigmyapp.api.RetrofitClient;
import com.obbe.pigmyapp.bluetooth.BTDeviceList2;
import com.obbe.pigmyapp.databinding.ActivityDailySummaryBinding;
import com.obbe.pigmyapp.model.DailySummaryReport;

import org.json.JSONArray;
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
import java.util.Locale;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DailySummaryActivity extends AppCompatActivity {

    ActivityDailySummaryBinding binding;
    private ApiService apiService;
    private DailySummaryReportAdapter adapter;

    private static BluetoothSocket btsocket;
    private static OutputStream btoutputstream;
    private static InputStream btinputstream;
    public static int LSBMAX_LINE_CHARS = 32;
    public static int MBMAX_LINE_CHARS = 16;
    public static int LSMAX_LINE_CHARS = 32;

    private List<DailySummaryReport> dailySummaryReports;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDailySummaryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        apiService = RetrofitClient.getApiService();

        getAllReports();
        dailySummaryReports = new ArrayList<>();

        binding.btnPrintDailyReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                AlertDialog.Builder builder = new AlertDialog.Builder(DailySummaryActivity.this);
                builder.setMessage("Generate Daily Report")
                        .setCancelable(true)
                        .setNegativeButton("No", (dialog, id) -> dialog.cancel())
                        .setPositiveButton("Yes", (dialog, id) -> {
                            dialog.dismiss();
                            connect();
                        });
                AlertDialog alertDialog = builder.create();
                alertDialog.show();
            }
        });
    }

    private void getAllReports() {
        Utils.displayCustomDialog(DailySummaryActivity.this);
        String date = Utils.getCurrentDate();
//        String date = "2025-05-10";
        Log.d("Date", date);
        Call<ResponseBody> call = apiService.overAllReports(date);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    Utils.dismissCustomDailog();
                    try {
                        String res = response.body().string();
                        Log.d("Reports", res);

                        JSONArray jsonArray = new JSONArray(res);

                        dailySummaryReports.clear();

                        for (int i = 0; i < jsonArray.length(); i++) {
                            JSONObject reportObject = jsonArray.getJSONObject(i);

                            String accountNo = reportObject.getString("customer_id");
                            String date = reportObject.getString("date");
                            String amount = reportObject.getString("amount");
                            String customer_name = reportObject.getString("customer_name");

                            DailySummaryReport dailyReport = new DailySummaryReport(accountNo, date, amount, customer_name);
                            dailySummaryReports.add(dailyReport);
                        }
                        setDataInListView(dailySummaryReports);


                    } catch (IOException | JSONException e) {
                        throw new RuntimeException(e);
                    }
                } else {
                    Utils.dismissCustomDailog();
                    Toast.makeText(DailySummaryActivity.this, "No Summary available for Today.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                Utils.dismissCustomDailog();
                Toast.makeText(DailySummaryActivity.this, "Response Failed : " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setDataInListView(List<DailySummaryReport> dailySummaryReports) {
        binding.btnPrintDailyReport.setVisibility(View.VISIBLE);

        ListView listView = binding.dailySummaryListView;

        LayoutInflater inflater = getLayoutInflater();
        View headerView = (ViewGroup) inflater.inflate(R.layout.item_listview_header, listView, false);
        View footerView = (ViewGroup) inflater.inflate(R.layout.item_listview_footer, listView, false);

        TextView totalAccount = footerView.findViewById(R.id.totalAccount);
        TextView totalAmount = footerView.findViewById(R.id.totalAmount);

        adapter = new DailySummaryReportAdapter(this, dailySummaryReports);

        listView.addHeaderView(headerView);
        listView.addFooterView(footerView);

        listView.setAdapter(adapter);

        int totalAccounts = dailySummaryReports.size(); // Total number of accountNo entries

        double totalAmountValue = 0.0;
        for (DailySummaryReport report : dailySummaryReports) {
            try {
                totalAmountValue += Double.parseDouble(report.getAmount()); // Add amount
            } catch (NumberFormatException e) {
                e.printStackTrace(); // Handle any conversion errors
            }
        }

        // Update the footer with the calculated totals
        totalAccount.setText(String.valueOf(totalAccounts)); // Display total accounts
        totalAmount.setText(String.format(Locale.getDefault(), "Rs. %.2f", totalAmountValue));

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

//    private void printLs() {
//
//        Log.d("TicketId4", "Printcalled");
////        Log.d("TicketId3", ticketId);
//
//        int BMax = 0, Smax = 0, Imax = 0;
//        byte[] nomalchar;
//        byte[] bigchar;
//        byte[] headr;
//        byte[] cent;
//        byte[] righ;
//        BMax = LSBMAX_LINE_CHARS;
//        Imax = MBMAX_LINE_CHARS;
//        Smax = LSMAX_LINE_CHARS;
//        nomalchar = new byte[]{0x1B, 0x21, 0X08};
//        bigchar = new byte[]{0x1B, 0x21, 0X20};
//        headr = new byte[]{0x1B, 0x21, 0X10};
//
//
//        try {
//            try {
//                Thread.sleep(1000);
//            } catch (InterruptedException e) {
//                e.printStackTrace();
//            }
//            btoutputstream = btsocket.getOutputStream();
//
//            Date today = new Date();
//            DateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd");
//            DateFormat timeFormatter = new SimpleDateFormat("hh:mm:ss");
//
//            String todayStr = dateFormatter.format(today);
//            String currentTimeStr = timeFormatter.format(today);
//
//
//            // Retrieve Ticket ID from SharedPreferences
////            SharedPreferences sharedPreferences = getSharedPreferences("MyPrefs", MODE_PRIVATE);
////            String ticketId = sharedPreferences.getString("ticketId", "");
//
//            /*HEADING START */
//            String agency_name = "";
//
//            agency_name = "Daily Reports";
//
//
//            String agency_name_formatted_to_printer = format_string_to_center_for_printer(agency_name, BMax);
//
//            String datedStr = "Date:" + todayStr + "      " + currentTimeStr;
//
//
//            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
//            SimpleDateFormat timeOutputFormat = new SimpleDateFormat("hh:mm:ss");
//
//
//            String str = String.format("%-8s%-10s%-8s%-6s\n", "A/C No.", "NAME", "DATE", "AMOUNT");
//
//            String str_formatted_to_printer = format_string_for_print(str, Smax);
//
//            TextView totalAccount = findViewById(R.id.totalAccount);
//            TextView totalAmount = findViewById(R.id.totalAmount);
//            String totalId = totalAccount.getText().toString().trim();
//            String billAmount = totalAmount.getText().toString().trim();
//
//            String thank_you = String.format("%-10s %-7s %-14s\n", "Total : ", totalId, billAmount);
//            String thank_you_formatted_to_printer = format_string_to_center_for_printer(thank_you, Smax);
//
//            String dashedLine_formatted_to_printer = format_dashed_line_for_printer(Smax);
//            String blankLine_formatted_to_printer = format_blank_line_for_printer(Imax);
//
//            btoutputstream.write(nomalchar, 0, nomalchar.length);
//            // Bill Header Printer
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write(headr, 0, headr.length);
//
//            btoutputstream.write(agency_name_formatted_to_printer.getBytes(), 0, agency_name_formatted_to_printer.getBytes().length);
//            btoutputstream.write(nomalchar, 0, nomalchar.length);
////            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
////            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
////            btoutputstream.write(datedStr_formatted_to_printer.getBytes(), 0, datedStr_formatted_to_printer.getBytes().length);
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//
//            btoutputstream.write(str_formatted_to_printer.getBytes(), 0, str_formatted_to_printer.getBytes().length);
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//
//            StringBuilder dailyReport = new StringBuilder();
//
//
//            for (DailySummaryReport report : dailySummaryReports) {
//                String accountNumber = report.getAccountNumber();
//                String date = report.getDate();
//                String amount = report.getAmount();
//                String name = report.getCustomer_name();
//
//                String formattedReport = String.format("%-8s%-10s%-8s%-6s\n", accountNumber,name, date, amount);
//                dailyReport.append(formattedReport);
//            }
//
//            btoutputstream.write(dailyReport.toString().getBytes());
//
//
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write(thank_you_formatted_to_printer.getBytes(), 0, thank_you_formatted_to_printer.getBytes().length);
//            btoutputstream.write(dashedLine_formatted_to_printer.getBytes(), 0, dashedLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write("\n".getBytes(), 0, "\n".getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
//            btoutputstream.write(blankLine_formatted_to_printer.getBytes(), 0, blankLine_formatted_to_printer.getBytes().length);
//
//            btoutputstream.flush();
//
//
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
//    }

//    private void printLs() {
//        Log.d("TicketId4", "Printcalled");
//
//        int BMax = LSBMAX_LINE_CHARS;
//        int Smax = LSMAX_LINE_CHARS;
//        int Imax = MBMAX_LINE_CHARS;
//
//        byte[] nomalchar = new byte[]{0x1B, 0x21, 0X08};
//        byte[] bigchar = new byte[]{0x1B, 0x21, 0X20};
//        byte[] headr = new byte[]{0x1B, 0x21, 0X10};
//
//        try {
//            Thread.sleep(1000);
//            btoutputstream = btsocket.getOutputStream();
//
//            Date today = new Date();
//            DateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd");
//            DateFormat timeFormatter = new SimpleDateFormat("hh:mm:ss");
//            String todayStr = dateFormatter.format(today);
//            String currentTimeStr = timeFormatter.format(today);
//
//            String agency_name = "Daily Reports";
//            String agency_name_formatted_to_printer = format_string_to_center_for_printer(agency_name, BMax);
//            String dashedLine = format_dashed_line_for_printer(Smax);
//            String blankLine = format_blank_line_for_printer(Imax);
//
//            // Prepare header row
//            String header = String.format("%-7s %-9s %-7s %-6s\n", "A/C No.", "NAME", "DATE", "AMNT");
//            String headerFormatted = format_string_for_print(header, Smax);
//
//            // Total at bottom
//            TextView totalAccount = findViewById(R.id.totalAccount);
//            TextView totalAmount = findViewById(R.id.totalAmount);
//            String totalId = totalAccount.getText().toString().trim();
//            String billAmount = totalAmount.getText().toString().trim();
//            String footer = String.format("%-10s %-7s %-14s\n", "Total : ", totalId, billAmount);
//            String footerFormatted = format_string_to_center_for_printer(footer, Smax);
//
//            // Write header section
//            btoutputstream.write(nomalchar);
//            btoutputstream.write(dashedLine.getBytes());
//            btoutputstream.write(headr);
//            btoutputstream.write(agency_name_formatted_to_printer.getBytes());
//            btoutputstream.write(nomalchar);
//            btoutputstream.write("\n".getBytes());
//            btoutputstream.write(dashedLine.getBytes());
//            btoutputstream.write("\n".getBytes());
//            btoutputstream.write(headerFormatted.getBytes());
//            btoutputstream.write(dashedLine.getBytes());
//            btoutputstream.write("\n".getBytes());
//
//            // === Body Rows ===
//            int[] columnWidths = {7, 9, 7, 6}; // Total = 32 including spaces
//            StringBuilder dailyReport = new StringBuilder();
//
//            for (DailySummaryReport report : dailySummaryReports) {
//                String[] fields = {
//                        report.getAccountNumber(),
//                        report.getCustomer_name(),
//                        report.getDate(),
//                        report.getAmount()
//                };
//
//                // Wrap each field
//                String[][] wrappedFields = new String[fields.length][];
//                int maxLines = 0;
//                for (int i = 0; i < fields.length; i++) {
//                    wrappedFields[i] = wrapText(fields[i], columnWidths[i]);
//                    maxLines = Math.max(maxLines, wrappedFields[i].length);
//                }
//
//                // Print line-by-line
//                for (int line = 0; line < maxLines; line++) {
//                    for (int col = 0; col < fields.length; col++) {
//                        String value = line < wrappedFields[col].length ? wrappedFields[col][line] : "";
//                        dailyReport.append(String.format("%-" + columnWidths[col] + "s", value));
//                        if (col < fields.length - 1) {
//                            dailyReport.append(" "); // Add space between columns
//                        }
//                    }
//                    dailyReport.append("\n");
//                }
//            }
//
//            // Print the report
//            btoutputstream.write(dailyReport.toString().getBytes());
//
//            // === Footer ===
//            btoutputstream.write(dashedLine.getBytes());
//            btoutputstream.write(footerFormatted.getBytes());
//            btoutputstream.write(dashedLine.getBytes());
//            btoutputstream.write("\n".getBytes());
//            btoutputstream.write(blankLine.getBytes());
//            btoutputstream.write(blankLine.getBytes());
//            btoutputstream.write(blankLine.getBytes());
//            btoutputstream.write(blankLine.getBytes());
//            btoutputstream.flush();
//
//        } catch (IOException | InterruptedException e) {
//            e.printStackTrace();
//        }
//    }

    private void printLs() {
        Log.d("TicketId4", "Printcalled");

        int BMax = LSBMAX_LINE_CHARS;
        int Smax = LSMAX_LINE_CHARS;
        int Imax = MBMAX_LINE_CHARS;

        byte[] nomalchar = new byte[]{0x1B, 0x21, 0x08};
        byte[] bigchar = new byte[]{0x1B, 0x21, 0x20};
        byte[] headr = new byte[]{0x1B, 0x21, 0x10};

        try {
            Thread.sleep(1000);
            btoutputstream = btsocket.getOutputStream();

            Date today = new Date();
            DateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd");
            DateFormat timeFormatter = new SimpleDateFormat("hh:mm:ss");
            String todayStr = dateFormatter.format(today);
            String currentTimeStr = timeFormatter.format(today);

            String agency_name = "Daily Reports";
            String agency_name_formatted_to_printer = format_string_to_center_for_printer(agency_name, BMax);
            String dashedLine = "--------------------------------"; // 32 characters
            String blankLine = format_blank_line_for_printer(Imax);

            // Total section
            TextView totalAccount = findViewById(R.id.totalAccount);
            TextView totalAmount = findViewById(R.id.totalAmount);
            String totalId = totalAccount.getText().toString().trim();
            String billAmount = totalAmount.getText().toString().trim();
            String footer = String.format("%-10s %-7s %-14s\n", "Total : ", totalId, billAmount);
            String footerFormatted = format_string_to_center_for_printer(footer, Smax);

            // === Header Section ===
            btoutputstream.write(nomalchar);
            btoutputstream.write(dashedLine.getBytes());
            btoutputstream.write(headr);
            btoutputstream.write(agency_name_formatted_to_printer.getBytes());
            btoutputstream.write(nomalchar);
            btoutputstream.write("\n".getBytes());
            btoutputstream.write(dashedLine.getBytes());
            btoutputstream.write("\n".getBytes());

            int acNoWidth = 12;
            int nameWidth = 19;
            int dateWidth = 12;
            int amtWidth = 19;


            StringBuilder dailyReport = new StringBuilder();

            for (DailySummaryReport report : dailySummaryReports) {
                String acNo = report.getAccountNumber();
                String name = report.getCustomer_name();
                String date = report.getDate();
                String amount = report.getAmount();

                // Wrap fields
                String[] acNoWrapped = wrapText(acNo, acNoWidth);
                String[] nameWrapped = wrapText(name, nameWidth);
                String[] dateWrapped = wrapText(date, dateWidth);
                String[] amountWrapped = wrapText(amount, amtWidth);

                int maxLine1 = Math.max(acNoWrapped.length, nameWrapped.length);
                int maxLine2 = Math.max(dateWrapped.length, amountWrapped.length);

                dailyReport.append(String.format("%-" + acNoWidth + "s %-"
                        + nameWidth + "s\n", "A/C No.", "NAME"));

                for (int i = 0; i < maxLine1; i++) {
                    String acLine = i < acNoWrapped.length ? acNoWrapped[i] : "";
                    String nameLine = i < nameWrapped.length ? nameWrapped[i] : "";
                    dailyReport.append(String.format("%-" + acNoWidth + "s %-"
                            + nameWidth + "s\n", acLine, nameLine));
                }

                dailyReport.append(String.format("%-" + dateWidth + "s %-"
                        + amtWidth + "s\n", "DATE", "AMNT"));

                for (int i = 0; i < maxLine2; i++) {
                    String dateLine = i < dateWrapped.length ? dateWrapped[i] : "";
                    String amtLine = i < amountWrapped.length ? amountWrapped[i] : "";
                    dailyReport.append(String.format("%-" + dateWidth + "s %-"
                            + amtWidth + "s\n", dateLine, amtLine));
                }


                // Add dashed line after each account
                dailyReport.append(dashedLine).append("\n");
            }

            // Print the report
            btoutputstream.write(dailyReport.toString().getBytes());

            // === Footer ===
            btoutputstream.write(dashedLine.getBytes());
            btoutputstream.write(footerFormatted.getBytes());
            btoutputstream.write(dashedLine.getBytes());
            btoutputstream.write("\n".getBytes());
            btoutputstream.write(blankLine.getBytes());
            btoutputstream.write(blankLine.getBytes());
            btoutputstream.write(blankLine.getBytes());
            btoutputstream.write(blankLine.getBytes());
            btoutputstream.flush();

        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
    }

    private String[] wrapText(String text, int width) {
        List<String> lines = new ArrayList<>();
        int index = 0;
        while (index < text.length()) {
            lines.add(text.substring(index, Math.min(index + width, text.length())));
            index += width;
        }
        return lines.toArray(new String[0]);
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