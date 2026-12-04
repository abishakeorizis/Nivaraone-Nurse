package com.nivaraone.nurse.ui.orders;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nivaraone.nurse.databinding.ItemTimelineBinding;
import com.nivaraone.nurse.model.TimelineEvent;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TimelineAdapter extends RecyclerView.Adapter<TimelineAdapter.ViewHolder> {

    private List<TimelineEvent> events = new ArrayList<>();

    public void setEvents(List<TimelineEvent> events) {
        this.events = events;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTimelineBinding binding = ItemTimelineBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TimelineEvent event = events.get(position);
        holder.binding.tvEventType.setText(event.getType());
        holder.binding.tvEventDetails.setText(event.getDetails());

        if (event.getTimestamp() != null) {
            SimpleDateFormat timeSdf = new SimpleDateFormat("hh:mm a", Locale.getDefault());
            SimpleDateFormat dateSdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
            holder.binding.tvEventTime.setText(timeSdf.format(event.getTimestamp().toDate()));
            holder.binding.tvEventDate.setText(dateSdf.format(event.getTimestamp().toDate()));
        }

        if (event.getCareGivenTime() != null && !event.getCareGivenTime().trim().isEmpty()) {
            holder.binding.layoutCareTime.setVisibility(View.VISIBLE);
            holder.binding.tvCareGivenTime.setText(event.getCareGivenTime());
        } else {
            holder.binding.layoutCareTime.setVisibility(View.GONE);
        }

        // Hide lines based on position
        holder.binding.viewTopLine.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        holder.binding.viewBottomLine.setVisibility(position == events.size() - 1 ? View.INVISIBLE : View.VISIBLE);
    }

    @Override
    public int getItemCount() {
        return events.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ItemTimelineBinding binding;
        ViewHolder(ItemTimelineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
