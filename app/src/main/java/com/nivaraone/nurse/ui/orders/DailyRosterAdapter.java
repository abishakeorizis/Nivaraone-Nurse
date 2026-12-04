package com.nivaraone.nurse.ui.orders;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nivaraone.nurse.databinding.ItemDailyRosterBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DailyRosterAdapter extends RecyclerView.Adapter<DailyRosterAdapter.ViewHolder> {

    private final List<Map<String, Object>> items = new ArrayList<>();

    public void setItems(List<Map<String, Object>> newItems) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDailyRosterBinding binding = ItemDailyRosterBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemDailyRosterBinding binding;

        ViewHolder(ItemDailyRosterBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Map<String, Object> day) {
            String dayNum = String.valueOf(day.get("dayNumber") != null ? day.get("dayNumber") : "");
            String date = String.valueOf(day.get("date") != null ? day.get("date") : "");
            String dayName = String.valueOf(day.get("dayName") != null ? day.get("dayName") : "");
            String nurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "Unassigned");
            String shiftTiming = String.valueOf(day.get("shiftTiming") != null ? day.get("shiftTiming") : "12h Shift");
            String status = String.valueOf(day.get("status") != null ? day.get("status") : "pending").toLowerCase();

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            String todayStr = sdf.format(new Date());

            boolean isToday = todayStr.equals(date);

            String title = "Day " + dayNum + " • " + date + (dayName.isEmpty() ? "" : " (" + dayName + ")") + (isToday ? " 📅 Today" : "");
            binding.tvRosterDayTitle.setText(title);
            binding.tvRosterNurseName.setText("Assigned Nurse: " + nurseName);
            binding.tvRosterShiftTiming.setText(shiftTiming);

            if ("completed".equalsIgnoreCase(status)) {
                binding.tvRosterStatusChip.setText("Completed");
                binding.tvRosterStatusChip.setTextColor(Color.parseColor("#0B3A94"));
                binding.tvRosterStatusChip.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DCE9FF")));
            } else if ("on_duty".equalsIgnoreCase(status) || "in_progress".equalsIgnoreCase(status) || "active".equalsIgnoreCase(status) || "accepted".equalsIgnoreCase(status) || (isToday && !"completed".equalsIgnoreCase(status))) {
                binding.tvRosterStatusChip.setText("On Duty / Active");
                binding.tvRosterStatusChip.setTextColor(Color.parseColor("#1D4ED8"));
                binding.tvRosterStatusChip.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#EFF6FF")));
            } else {
                binding.tvRosterStatusChip.setText("Pending");
                binding.tvRosterStatusChip.setTextColor(Color.parseColor("#B45309"));
                binding.tvRosterStatusChip.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FEF3C7")));
            }
        }
    }
}
