package com.nivaraone.nurse.ui.attendance;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.nivaraone.nurse.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AttendanceHistoryAdapter extends RecyclerView.Adapter<AttendanceHistoryAdapter.HistoryViewHolder> {

    private List<DocumentSnapshot> historyList = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat dateTimeFormat = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault());

    public void setHistoryList(List<DocumentSnapshot> list) {
        this.historyList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_attendance_history, parent, false);
        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        DocumentSnapshot doc = historyList.get(position);
        holder.bind(doc);
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvHistoryDate;
        private final TextView tvHistoryStatus;
        private final TextView tvHistoryPunchIn;
        private final TextView tvHistoryPunchOut;
        private final TextView tvHistoryTotalHours;
        private final TextView tvHistoryAddress;

        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHistoryDate = itemView.findViewById(R.id.tvHistoryDate);
            tvHistoryStatus = itemView.findViewById(R.id.tvHistoryStatus);
            tvHistoryPunchIn = itemView.findViewById(R.id.tvHistoryPunchIn);
            tvHistoryPunchOut = itemView.findViewById(R.id.tvHistoryPunchOut);
            tvHistoryTotalHours = itemView.findViewById(R.id.tvHistoryTotalHours);
            tvHistoryAddress = itemView.findViewById(R.id.tvHistoryAddress);
        }

        public void bind(DocumentSnapshot doc) {
            Timestamp in = doc.getTimestamp("punchInTime");
            Timestamp out = doc.getTimestamp("punchOutTime");
            String status = doc.getString("status");
            String address = doc.getString("punchInAddress");

            if (address == null || address.isEmpty()) {
                address = doc.getString("punchOutAddress");
            }

            if (in != null) {
                tvHistoryDate.setText(dateFormat.format(in.toDate()));
                tvHistoryPunchIn.setText(dateTimeFormat.format(in.toDate()));
            } else {
                String dateStr = doc.getString("date");
                tvHistoryDate.setText(dateStr != null ? dateStr : "Attendance Record");
                tvHistoryPunchIn.setText("--");
            }

            if (out != null) {
                tvHistoryPunchOut.setText(dateTimeFormat.format(out.toDate()));
                tvHistoryStatus.setText("COMPLETED");
                tvHistoryStatus.setBackgroundResource(R.drawable.bg_status_completed);

                if (in != null) {
                    long diffMillis = Math.max(0, out.toDate().getTime() - in.toDate().getTime());
                    long hours = diffMillis / (1000 * 60 * 60);
                    long minutes = (diffMillis / (1000 * 60)) % 60;
                    long seconds = (diffMillis / 1000) % 60;

                    if (hours > 0) {
                        tvHistoryTotalHours.setText(hours + "h " + minutes + "m");
                    } else if (minutes > 0) {
                        tvHistoryTotalHours.setText(minutes + "m " + seconds + "s");
                    } else {
                        tvHistoryTotalHours.setText(seconds + "s");
                    }
                } else {
                    Double total = doc.getDouble("totalHours");
                    if (total != null && total > 0) {
                        long totalMins = Math.round(total * 60);
                        long h = totalMins / 60;
                        long m = totalMins % 60;
                        tvHistoryTotalHours.setText(h > 0 ? h + "h " + m + "m" : m + "m");
                    } else {
                        tvHistoryTotalHours.setText("--");
                    }
                }
            } else if (in != null) {
                tvHistoryPunchOut.setText("--");
                tvHistoryStatus.setText("PRESENT");
                tvHistoryStatus.setBackgroundResource(R.drawable.bg_status_accepted);

                long diffMillis = Math.max(0, System.currentTimeMillis() - in.toDate().getTime());
                long hours = diffMillis / (1000 * 60 * 60);
                long minutes = (diffMillis / (1000 * 60)) % 60;
                if (hours > 0) {
                    tvHistoryTotalHours.setText(hours + "h " + minutes + "m (Active)");
                } else {
                    tvHistoryTotalHours.setText(minutes + "m (Active)");
                }
            } else {
                tvHistoryPunchOut.setText("--");
                tvHistoryStatus.setText("PRESENT");
                tvHistoryStatus.setBackgroundResource(R.drawable.bg_status_accepted);
                tvHistoryTotalHours.setText("In Progress");
            }

            tvHistoryAddress.setText(address != null && !address.isEmpty() ? address : "Location recorded");
        }
    }
}
