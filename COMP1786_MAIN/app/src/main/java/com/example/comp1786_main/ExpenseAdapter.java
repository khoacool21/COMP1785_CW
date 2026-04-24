package com.example.comp1786_main;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * RecyclerView adapter for displaying expense rows.
 * Each item shows: amount+currency, type, date, claimant, status badge, payment method.
 */
public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ViewHolder> {

    public interface OnExpenseClickListener {
        void onItemClick(String[] expenseRow);
    }

    private List<String[]>       expenses;
    private OnExpenseClickListener listener;

    public ExpenseAdapter(List<String[]> expenses, OnExpenseClickListener listener) {
        this.expenses  = expenses;
        this.listener  = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String[] e = expenses.get(position);
        holder.bind(e);
    }

    @Override
    public int getItemCount() {
        return expenses == null ? 0 : expenses.size();
    }

    public void updateList(List<String[]> newList) {
        this.expenses = newList;
        notifyDataSetChanged();
    }

    public void removeItem(int position) {
        if (position >= 0 && position < expenses.size()) {
            expenses.remove(position);
            notifyItemRemoved(position);
        }
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvAmount, tvType, tvExpenseCode, tvDate,
                tvClaimant, tvStatus, tvPaymentMethod, tvDescription;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAmount        = itemView.findViewById(R.id.tvAmount);
            tvType          = itemView.findViewById(R.id.tvType);
            tvExpenseCode   = itemView.findViewById(R.id.tvExpenseCode);
            tvDate          = itemView.findViewById(R.id.tvDate);
            tvClaimant      = itemView.findViewById(R.id.tvClaimant);
            tvStatus        = itemView.findViewById(R.id.tvStatus);
            tvPaymentMethod = itemView.findViewById(R.id.tvPaymentMethod);
            tvDescription   = itemView.findViewById(R.id.tvDescription);

            itemView.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onItemClick(expenses.get(pos));
                }
            });
        }

        void bind(String[] e) {
            // Amount — format with currency symbol
            String currency  = e[DatabaseHelper.IDX_EXP_CURR];
            String symbol;
            switch (currency) {
                case "USD": symbol = "$"; break;
                case "EUR": symbol = "\u20AC"; break;
                case "AUD": symbol = "A$"; break;
                case "CAD": symbol = "C$"; break;
                default:    symbol = "\u00A3"; break; // GBP
            }
            tvAmount.setText(String.format("%s%.2f", symbol,
                    Double.parseDouble(e[DatabaseHelper.IDX_EXP_AMOUNT])));

            tvType.setText(e[DatabaseHelper.IDX_EXP_TYPE]);
            String expenseCode = e[DatabaseHelper.IDX_EXP_CODE];
            if (expenseCode != null && !expenseCode.trim().isEmpty()) {
                tvExpenseCode.setVisibility(View.VISIBLE);
                tvExpenseCode.setText("Expense ID: " + expenseCode);
            } else {
                tvExpenseCode.setVisibility(View.GONE);
            }
            tvDate.setText("Date: " + e[DatabaseHelper.IDX_EXP_DATE]);
            tvClaimant.setText("Claimant: " + e[DatabaseHelper.IDX_EXP_CLAIM]);
            tvPaymentMethod.setText("Paid via: " + e[DatabaseHelper.IDX_EXP_PAYM]);

            // Status badge with colour
            String status = e[DatabaseHelper.IDX_EXP_STATUS];
            tvStatus.setText(status);
            int bgColor;
            switch (status) {
                case "Paid":
                case "Approved":
                    bgColor = Color.parseColor("#A5D6A7");
                    break;
                case "Reimbursed":
                    bgColor = Color.parseColor("#BBDEFB");
                    break;
                case "Rejected":
                    bgColor = Color.parseColor("#FFCDD2");
                    break;
                default:
                    bgColor = Color.parseColor("#FFF9C4");
                    break;
            }
            tvStatus.getBackground().setTint(bgColor);

            // Optional description
            String desc = e[DatabaseHelper.IDX_EXP_DESC];
            if (desc != null && !desc.trim().isEmpty()) {
                tvDescription.setVisibility(View.VISIBLE);
                tvDescription.setText(desc);
            } else {
                tvDescription.setVisibility(View.GONE);
            }
        }
    }
}
