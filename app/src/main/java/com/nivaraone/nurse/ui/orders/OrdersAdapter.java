package com.nivaraone.nurse.ui.orders;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nivaraone.nurse.R;
import com.nivaraone.nurse.model.DailyAssignmentItem;
import com.nivaraone.nurse.model.Order;
import com.nivaraone.nurse.utils.Constants;

import java.util.List;

public class OrdersAdapter extends RecyclerView.Adapter<OrdersAdapter.OrderViewHolder> {

    public interface OnOrderClickListener {
        void onOrderClick(Order order);
    }

    private List<DailyAssignmentItem> items;
    private final OnOrderClickListener listener;

    public OrdersAdapter(List<DailyAssignmentItem> items, OnOrderClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void updateItems(List<DailyAssignmentItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_order, parent, false);
        return new OrderViewHolder(view);
    }

    private boolean isShiftClickable(DailyAssignmentItem item) {
        if (item == null) return true;

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        java.util.Date now = new java.util.Date();
        String todayStr = sdf.format(now);
        String itemDate = item.getDate() != null ? item.getDate().trim() : "";

        if (itemDate.isEmpty() || todayStr.equals(itemDate)) {
            return true;
        }

        if (itemDate.compareTo(todayStr) < 0) {
            return true;
        }

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(now);
        cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
        String tomorrowStr = sdf.format(cal.getTime());

        if (tomorrowStr.equals(itemDate)) {
            return true;
        }

        return false;
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        DailyAssignmentItem item = items.get(position);
        holder.bind(item);
        holder.itemView.setOnClickListener(v -> {
            if (item.getParentOrder() != null) {
                if (!isShiftClickable(item)) {
                    android.widget.Toast.makeText(v.getContext(),
                            "Upcoming assignment (Day " + item.getDayNumber() + " • " + item.getDate() + "). Locked until shift date.",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }

                Intent intent = new Intent(v.getContext(), OrderDetailActivity.class);
                intent.putExtra(Constants.EXTRA_ORDER_ID, item.getParentOrder().getOrderId());
                intent.putExtra("EXTRA_DAY_NUMBER", item.getDayNumber());
                intent.putExtra("EXTRA_SHIFT_DATE", item.getDate());
                intent.putExtra("EXTRA_SHIFT_TIMING", item.getShiftTiming());
                v.getContext().startActivity(intent);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }

    static class OrderViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvDayRosterHeader;
        private final TextView tvPatientInitial;
        private final TextView tvPatientName;
        private final TextView tvServiceType;
        private final TextView tvStatus;
        private final TextView tvAddress;
        private final TextView tvScheduledTime;
        private final TextView tvOrderId;
        private final View layoutRating;
        private final TextView tvOrderRating;

        OrderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDayRosterHeader = itemView.findViewById(R.id.tvDayRosterHeader);
            tvPatientInitial = itemView.findViewById(R.id.tvPatientInitial);
            tvPatientName = itemView.findViewById(R.id.tvPatientName);
            tvServiceType = itemView.findViewById(R.id.tvServiceType);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvAddress = itemView.findViewById(R.id.tvAddress);
            tvScheduledTime = itemView.findViewById(R.id.tvScheduledTime);
            tvOrderId = itemView.findViewById(R.id.tvOrderId);
            layoutRating = itemView.findViewById(R.id.layoutRating);
            tvOrderRating = itemView.findViewById(R.id.tvOrderRating);
        }

        void bind(DailyAssignmentItem item) {
            tvPatientName.setText(item.getPatientName());

            String pName = item.getPatientName();
            String initial = "P";
            if (pName != null && !pName.trim().isEmpty()) {
                initial = String.valueOf(pName.trim().charAt(0)).toUpperCase();
            }
            if (tvPatientInitial != null) {
                tvPatientInitial.setText(initial);
            }
            tvServiceType.setText(item.getServiceType());

            String status = item.getDayStatus();
            if (status == null) status = "pending";

            boolean isCompleted = "completed".equalsIgnoreCase(status);

            if (isCompleted) {
                tvAddress.setText("Masked for Privacy");
            } else {
                tvAddress.setText(item.getAddress());
            }

            tvOrderId.setText("#" + (item.getOrderId() != null
                    ? item.getOrderId().substring(0, Math.min(6, item.getOrderId().length())).toUpperCase()
                    : "—"));

            // Check if Yesterday's shift
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
            java.util.Calendar cal = java.util.Calendar.getInstance();
            String todayStr = sdf.format(cal.getTime());
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1);
            String yesterdayStr = sdf.format(cal.getTime());

            boolean isYesterday = yesterdayStr.equals(item.getDate());

            if (isYesterday) {
                itemView.setAlpha(0.55f); // Low transparency for Yesterday's assignment
            } else {
                itemView.setAlpha(1.0f);
            }

            // Roster Day Header
            if (item.getDayNumber() > 0 && item.getDate() != null && !item.getDate().isEmpty()) {
                tvDayRosterHeader.setVisibility(View.VISIBLE);
                String prefix = isYesterday ? "Yesterday (Day " + item.getDayNumber() + ")" : "Day " + item.getDayNumber();
                String header = prefix + " • " + item.getDate() + (item.getDayName() != null && !item.getDayName().isEmpty() ? " (" + item.getDayName() + ")" : "") + " • " + item.getShiftTiming();
                tvDayRosterHeader.setText(header);
                tvScheduledTime.setText("Assigned Shift: " + item.getShiftTiming());
            } else {
                tvDayRosterHeader.setVisibility(View.GONE);
                tvScheduledTime.setText(item.getDate());
            }

            // Status badge
            String displayStatus = status.replace("_", " ").toUpperCase();
            if ("ACCEPTED".equals(displayStatus) || "IN PROGRESS".equals(displayStatus) || "ACTIVE".equals(displayStatus) || "CONFIRMED".equals(displayStatus)) {
                displayStatus = "ON DUTY";
            }
            tvStatus.setText(displayStatus);

            int bgRes;
            switch (status.toLowerCase()) {
                case "assigned":
                case "pending":
                    bgRes = R.drawable.bg_status_pending; break;
                case "accepted":
                case "confirmed":
                    bgRes = R.drawable.bg_status_accepted; break;
                case "in_progress":
                case "on duty":
                case "active":
                    bgRes = R.drawable.bg_status_inprogress; break;
                case "completed":
                    bgRes = R.drawable.bg_status_completed; break;
                case "cancelled":
                    bgRes = R.drawable.bg_status_cancelled; break;
                default:
                    bgRes = R.drawable.bg_status_pending; break;
            }
            tvStatus.setBackgroundResource(bgRes);

            // Rating display for completed orders (prefer per-day rating if available)
            double displayRating = item.getDayRating() > 0
                    ? item.getDayRating()
                    : (item.getParentOrder() != null ? item.getParentOrder().getRating() : 0.0);
            if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status) && displayRating > 0) {
                layoutRating.setVisibility(View.VISIBLE);
                tvOrderRating.setText("★ " + displayRating);
            } else {
                layoutRating.setVisibility(View.GONE);
            }
        }
    }
}
