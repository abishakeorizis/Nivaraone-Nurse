package com.nivaraone.nurse.ui.orders;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nivaraone.nurse.databinding.FragmentOrdersBinding;
import com.nivaraone.nurse.model.DailyAssignmentItem;
import com.nivaraone.nurse.model.Order;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class OrdersFragment extends Fragment {

    private FragmentOrdersBinding binding;
    private FirebaseFirestore db;
    private SessionManager session;
    private OrdersAdapter adapter;
    private List<DailyAssignmentItem> allDailyItems = new ArrayList<>();
    private String currentFilter = "today";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        session = new SessionManager(requireContext());

        // Setup RecyclerView
        adapter = new OrdersAdapter(new ArrayList<>(), order -> {
            Intent intent = new Intent(requireContext(), OrderDetailActivity.class);
            intent.putExtra(Constants.EXTRA_ORDER_ID, order.getOrderId());
            startActivity(intent);
        });
        binding.rvOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvOrders.setAdapter(adapter);

        // Tabs
        setupTabs();

        // SwipeRefresh
        binding.swipeRefresh.setColorSchemeResources(
                com.nivaraone.nurse.R.color.primary_blue,
                com.nivaraone.nurse.R.color.primary_blue_dark);
        binding.swipeRefresh.setOnRefreshListener(this::loadOrders);

        loadOrders();
    }

    private void setupTabs() {
        binding.tabLayout.removeAllTabs();
        String[] tabs = {"Today (0)", "Upcoming (0)"};
        for (String tab : tabs) {
            binding.tabLayout.addTab(binding.tabLayout.newTab().setText(tab));
        }

        binding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switch (tab.getPosition()) {
                    case 0: currentFilter = "today"; break;
                    case 1: currentFilter = "upcoming"; break;
                    default: currentFilter = "today"; break;
                }
                filterOrders();
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private com.google.firebase.firestore.ListenerRegistration ordersListener;

    public static boolean isNurseMatching(String docNurseId, String docNurseName, SessionManager session) {
        if (session == null) return false;
        String curId = session.getNurseId();
        String curName = session.getNurseName();
        String curPhone = session.getNursePhone();

        if (curId != null && !curId.trim().isEmpty() && docNurseId != null && !docNurseId.trim().isEmpty()) {
            if (curId.equalsIgnoreCase(docNurseId.trim())) return true;
        }

        if (curName != null && !curName.trim().isEmpty()) {
            String nameLower = curName.trim().toLowerCase();
            if (docNurseName != null && !docNurseName.trim().isEmpty()) {
                String docNameLower = docNurseName.trim().toLowerCase();
                if (docNameLower.contains(nameLower) || nameLower.contains(docNameLower)) return true;
            }
            if (docNurseId != null && !docNurseId.trim().isEmpty()) {
                String docIdLower = docNurseId.trim().toLowerCase();
                if (docIdLower.contains(nameLower) || nameLower.contains(docIdLower)) return true;
            }
        }

        if (curPhone != null && !curPhone.trim().isEmpty() && docNurseId != null && !docNurseId.trim().isEmpty()) {
            if (docNurseId.trim().contains(curPhone.trim())) return true;
        }

        return false;
    }

    public static boolean isNurseAssignedToOrder(Order order, SessionManager session) {
        if (order == null || session == null) return false;
        if (isNurseMatching(order.getNurseId(), order.getNurseName(), session)) return true;
        if (order.getDailySchedule() != null) {
            for (Map<String, Object> day : order.getDailySchedule()) {
                String dayNurseId = String.valueOf(day.get("nurseId") != null ? day.get("nurseId") : "");
                String dayNurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "");
                if (isNurseMatching(dayNurseId, dayNurseName, session)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static String getDailyItemCategory(DailyAssignmentItem item) {
        if (item == null) return "past";

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        java.util.Calendar cal = java.util.Calendar.getInstance();
        String todayStr = sdf.format(cal.getTime());
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1);
        String yesterdayStr = sdf.format(cal.getTime());

        String status = item.getDayStatus() != null ? item.getDayStatus().toLowerCase() : "";
        String itemDate = item.getDate() != null ? item.getDate().trim() : "";

        if (!itemDate.isEmpty()) {
            if (todayStr.equals(itemDate) || yesterdayStr.equals(itemDate)) {
                return "today";
            } else if (itemDate.compareTo(todayStr) > 0) {
                if ("completed".equals(status) || "cancelled".equals(status)) {
                    return "past";
                }
                return "upcoming";
            } else {
                return "past";
            }
        }

        if ("completed".equals(status) || "cancelled".equals(status)) {
            return "past";
        }
        return "today";
    }

    private void loadOrders() {
        if (session.getNurseId().isEmpty()) return;

        binding.swipeRefresh.setRefreshing(true);

        if (ordersListener != null) ordersListener.remove();

        ordersListener = db.collection(Constants.COLLECTION_ORDERS)
                .addSnapshotListener((querySnapshot, error) -> {
                    binding.swipeRefresh.setRefreshing(false);
                    if (error != null || querySnapshot == null) return;

                    allDailyItems.clear();
                    for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        try {
                            Order order = doc.toObject(Order.class);
                            if (order != null) {
                                order.setOrderId(doc.getId());

                                if (order.getDailySchedule() != null && !order.getDailySchedule().isEmpty()) {
                                    for (Map<String, Object> day : order.getDailySchedule()) {
                                        String dayNurseId = String.valueOf(day.get("nurseId") != null ? day.get("nurseId") : "");
                                        String dayNurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "");
                                        if (isNurseMatching(dayNurseId, dayNurseName, session)) {
                                            DailyAssignmentItem item = DailyAssignmentItem.createFromScheduleMap(order, day);
                                            if (item != null) allDailyItems.add(item);
                                        }
                                    }
                                } else if (isNurseMatching(order.getNurseId(), order.getNurseName(), session)) {
                                    DailyAssignmentItem item = DailyAssignmentItem.createFromSingleOrder(order);
                                    if (item != null) allDailyItems.add(item);
                                }
                            }
                        } catch (Exception e) {
                            android.util.Log.e("ORDERS_DESERIALIZE", "Error parsing order: " + doc.getId(), e);
                        }
                    }
                    updateTabTitles();
                    filterOrders();
                });
    }

    private void updateTabTitles() {
        int todayCount = 0;
        int upcomingCount = 0;

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String todayStr = sdf.format(new java.util.Date());

        for (DailyAssignmentItem item : allDailyItems) {
            String cat = getDailyItemCategory(item);
            if ("today".equals(cat)) {
                if (todayStr.equals(item.getDate())) {
                    todayCount++;
                }
            } else if ("upcoming".equals(cat)) {
                upcomingCount++;
            }
        }

        setTabText(0, "Today (" + todayCount + ")");
        setTabText(1, "Upcoming (" + upcomingCount + ")");
    }

    private void setTabText(int index, String text) {
        TabLayout.Tab tab = binding.tabLayout.getTabAt(index);
        if (tab != null) tab.setText(text);
    }

    private void filterOrders() {
        List<DailyAssignmentItem> filtered = new ArrayList<>();

        for (DailyAssignmentItem item : allDailyItems) {
            String cat = getDailyItemCategory(item);
            if (currentFilter.equalsIgnoreCase(cat)) {
                filtered.add(item);
            }
        }

        if ("today".equalsIgnoreCase(currentFilter)) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
            String todayStr = sdf.format(new java.util.Date());

            Collections.sort(filtered, (i1, i2) -> {
                boolean is1Today = todayStr.equals(i1.getDate());
                boolean is2Today = todayStr.equals(i2.getDate());

                if (is1Today && !is2Today) return -1;
                if (!is1Today && is2Today) return 1;

                return 0;
            });
        }

        adapter.updateItems(filtered);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (ordersListener != null) ordersListener.remove();
    }
}
