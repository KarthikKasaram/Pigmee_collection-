package com.obbe.pigmyapp.adapter;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.obbe.pigmyapp.R;
import com.obbe.pigmyapp.model.DailySummaryReport;

import java.util.ArrayList;
import java.util.List;

public class DailySummaryReportAdapter extends ArrayAdapter<DailySummaryReport> {

    private final Context mContext;
    private List<DailySummaryReport> dailySummaryReports;

    public DailySummaryReportAdapter(@NonNull Context context, List<DailySummaryReport> list) {
        super(context, 0, list);
        mContext = context;
        dailySummaryReports = list;

    }
    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View listItem = convertView;
        if (listItem == null) {
            listItem = LayoutInflater.from(mContext).inflate(R.layout.item_daily_summary, parent, false);
        }
        DailySummaryReport currentItem = dailySummaryReports.get(position);

        TextView accountNumber = listItem.findViewById(R.id.text_accountNo);
        TextView accountName = listItem.findViewById(R.id.text_accountName);

        accountNumber.setText(currentItem.getAccountNumber());
        accountName.setText(currentItem.getCustomer_name());


        TextView date = listItem.findViewById(R.id.text_billDate);
        date.setText(currentItem.getDate());


        TextView amount = listItem.findViewById(R.id.text_billAMount);
        amount.setText(currentItem.getAmount());

        return listItem;
    }
}
