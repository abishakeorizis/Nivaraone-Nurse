package com.nivaraone.nurse.ui.orders;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nivaraone.nurse.databinding.ItemMedicationNoteBinding;
import com.nivaraone.nurse.model.MedicationItem;

import java.util.ArrayList;
import java.util.List;

public class MedicationNotesAdapter extends RecyclerView.Adapter<MedicationNotesAdapter.ViewHolder> {

    private final List<MedicationItem> items = new ArrayList<>();

    public void setItems(List<MedicationItem> newItems) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMedicationNoteBinding binding = ItemMedicationNoteBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), position + 1);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemMedicationNoteBinding binding;

        ViewHolder(ItemMedicationNoteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(MedicationItem item, int index) {
            binding.tvIndex.setText(index + ".");
            binding.tvName.setText(item.getName());

            // Type Badge Color & Text
            String type = item.getType() != null ? item.getType() : "Tab";
            binding.tvTypeBadge.setText(type);
            styleTypeBadge(type);

            // Dosage
            String dosage = item.getDosage();
            if (dosage != null && !dosage.trim().isEmpty()) {
                binding.tvDosageBadge.setVisibility(View.VISIBLE);
                binding.tvDosageBadge.setText(dosage);
            } else {
                binding.tvDosageBadge.setVisibility(View.GONE);
            }

            // Timing Summary (e.g. 1-0-0-1)
            String summary = item.getTimingSummary();
            binding.tvTimingSummary.setText(summary);

            // Timing Pills
            List<String> timings = item.getTiming();
            binding.pillMorning.setVisibility(timings.contains("Morning") ? View.VISIBLE : View.GONE);
            binding.pillAfternoon.setVisibility(timings.contains("Afternoon") ? View.VISIBLE : View.GONE);
            binding.pillEvening.setVisibility(timings.contains("Evening") ? View.VISIBLE : View.GONE);
            binding.pillNight.setVisibility(timings.contains("Night") ? View.VISIBLE : View.GONE);

            // Food Relation
            String food = item.getFoodRelation();
            if (food != null && !food.trim().isEmpty()) {
                binding.tvFoodRelation.setVisibility(View.VISIBLE);
                binding.tvFoodRelation.setText(food);
            } else {
                binding.tvFoodRelation.setVisibility(View.GONE);
            }

            // Doctor Notes
            String notes = item.getNotes();
            if (notes != null && !notes.trim().isEmpty()) {
                binding.layoutNotes.setVisibility(View.VISIBLE);
                binding.tvNotes.setText(notes);
            } else {
                binding.layoutNotes.setVisibility(View.GONE);
            }
        }

        private void styleTypeBadge(String type) {
            int textColor;
            int bgColor;
            switch (type.toLowerCase()) {
                case "inj":
                case "injection":
                    textColor = Color.parseColor("#1D4ED8"); // Blue
                    bgColor = Color.parseColor("#EFF6FF");
                    break;
                case "syp":
                case "syrup":
                    textColor = Color.parseColor("#EA580C"); // Orange
                    bgColor = Color.parseColor("#FFEDD5");
                    break;
                case "cap":
                case "capsule":
                    textColor = Color.parseColor("#7C3AED"); // Purple
                    bgColor = Color.parseColor("#F3E8FF");
                    break;
                case "neb":
                case "nebulizer":
                    textColor = Color.parseColor("#0D9488"); // Teal
                    bgColor = Color.parseColor("#CCFBF1");
                    break;
                case "tab":
                case "tablet":
                default:
                    textColor = Color.parseColor("#D97706"); // Amber
                    bgColor = Color.parseColor("#FEF3C7");
                    break;
            }
            binding.tvTypeBadge.setTextColor(textColor);
            binding.tvTypeBadge.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        }
    }
}
