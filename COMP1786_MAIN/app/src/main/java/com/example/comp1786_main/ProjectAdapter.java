package com.example.comp1786_main;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ProjectAdapter
        extends RecyclerView.Adapter<ProjectAdapter.ViewHolder> {

    private List<String[]> projects;
    private final OnProjectActionListener listener;

    // Interface so the Activity handles clicks (not the adapter)
    public interface OnProjectActionListener {
        void onDelete(int position, long projectDbId);
        void onItemClick(String[] project);
    }

    public ProjectAdapter(List<String[]> projects, OnProjectActionListener listener) {
        this.projects = projects;
        this.listener = listener;
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_project, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String[] p = projects.get(position);

        holder.tvName.setText(p[DatabaseHelper.IDX_NAME]);
        holder.tvStatus.setText("Status: " + p[DatabaseHelper.IDX_STATUS]);
        holder.tvMeta.setText(
                "Manager: " + p[DatabaseHelper.IDX_MGR]
                        + "  |  Budget: £" + p[DatabaseHelper.IDX_BUDGET]
        );

        // Whole card click → view full details
        holder.itemView.setOnClickListener(v -> listener.onItemClick(p));

        // Delete button click
        holder.btnDelete.setOnClickListener(v -> {
            long dbId = Long.parseLong(p[DatabaseHelper.IDX_ID]);
            listener.onDelete(position, dbId);
        });
    }

    @Override
    public int getItemCount() { return projects.size(); }

    // Called from Activity after a delete to refresh the list
    public void removeItem(int position) {
        projects.remove(position);
        notifyItemRemoved(position);
        notifyItemRangeChanged(position, projects.size());
    }

    // Called from Activity to swap in a new filtered list (used in Week 4 search)
    public void updateList(List<String[]> newList) {
        this.projects = newList;
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvStatus, tvMeta;
        Button   btnDelete;

        ViewHolder(View v) {
            super(v);
            tvName    = v.findViewById(R.id.tvItemName);
            tvStatus  = v.findViewById(R.id.tvItemStatus);
            tvMeta    = v.findViewById(R.id.tvItemMeta);
            btnDelete = v.findViewById(R.id.btnDelete);
        }
    }
}
