package com.obbe.pigmyapp.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.obbe.pigmyapp.model.AllReports;
import com.obbe.pigmyapp.R;

import java.util.List;

public class AllReportsAdapter extends RecyclerView.Adapter<AllReportsAdapter.ReportViewHolder> {

    private List<AllReports> reportList;

    public AllReportsAdapter(List<AllReports> reportList) {
        this.reportList = reportList;
    }

    public static class ReportViewHolder extends RecyclerView.ViewHolder {
        TextView accountNo, accountName, date, time, amount, location, transactionType, paymentType;

        public ReportViewHolder(View view) {
            super(view);
            accountNo = view.findViewById(R.id.accountNo);
            accountName = view.findViewById(R.id.accountName);
            date = view.findViewById(R.id.date);
            time = view.findViewById(R.id.time);
            amount = view.findViewById(R.id.amount);
            location = view.findViewById(R.id.location);
            transactionType = view.findViewById(R.id.transactionType);
            paymentType = view.findViewById(R.id.paymentType);
        }
    }

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_all_reports, parent, false);
        return new ReportViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position) {

        AllReports currentReport = reportList.get(position);

        // Bind the report data to the views
        holder.accountNo.setText("Account No.: " + currentReport.getAccountNo());
        holder.accountName.setText("Account Name.: " + currentReport.getAccountName());
        holder.date.setText("Date: " + currentReport.getDate());
        holder.time.setText("Time: " + currentReport.getTime());
        holder.amount.setText("Amount: " + currentReport.getAmount());
        holder.location.setText("Location: " + currentReport.getLocation());
        holder.transactionType.setText("Transaction Type: " + currentReport.getTransactionType());
        holder.paymentType.setText("Payment Type: " + currentReport.getCollectionType());
    }

    @Override
    public int getItemCount() {
        return reportList.size();
    }
}
