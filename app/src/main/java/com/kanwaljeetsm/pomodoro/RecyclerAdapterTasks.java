package com.kanwaljeetsm.pomodoro;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiresApi(api = Build.VERSION_CODES.O)
public class RecyclerAdapterTasks extends RecyclerView.Adapter<RecyclerAdapterTasks.TaskViewHolder> {

    public interface OnTaskActionListener {
        void onEditTask(Task task);
        void onDeleteTask(Task task);
        void onStatusChanged(Task task, boolean isCompleted);
        void onLinkSessions(Task task);
    }

    private final Context context;
    private final List<Task> taskList;
    private final OnTaskActionListener listener;
    private final Map<String, Integer> sessionCounts = new HashMap<>();
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public RecyclerAdapterTasks(Context context, List<Task> taskList, OnTaskActionListener listener) {
        this.context = context;
        this.taskList = taskList;
        this.listener = listener;
        updateSessionCounts();
    }

    public void updateSessionCounts() {
        sessionCounts.clear();
        List<DataActivityHistory> history = HistoryStorage.loadHistory(context);
        for (DataActivityHistory h : history) {
            if (h.getTaskId() != null && !h.getTaskId().isEmpty()) {
                sessionCounts.put(h.getTaskId(), sessionCounts.getOrDefault(h.getTaskId(), 0) + 1);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        Task task = taskList.get(position);

        holder.txtTaskTitle.setText(task.getTitle());
        holder.txtTaskDescription.setText(task.getDescription() != null && !task.getDescription().isEmpty()
                ? task.getDescription() : "No description provided");

        String startDateStr = task.getStartDate() != null ? task.getStartDate().format(dateFormatter) : "N/A";
        String endDateStr = task.getExpectedEndDate() != null ? task.getExpectedEndDate().format(dateFormatter) : "N/A";
        holder.txtDateRange.setText("Start: " + startDateStr + "\nEnd: " + endDateStr);

        int count = sessionCounts.getOrDefault(task.getId(), 0);
        holder.txtSessionsCount.setText(count + (count == 1 ? " session" : " sessions"));

        // Color indicator
        int color = Color.parseColor("#2196F3");
        try {
            if (task.getColorCode() != null && !task.getColorCode().isEmpty()) {
                color = Color.parseColor(task.getColorCode());
            }
        } catch (Exception e) {
            color = Color.parseColor("#2196F3");
        }
        holder.colorIndicator.getBackground().setTint(color);

        // Handle Status Styling
        holder.chkComplete.setOnCheckedChangeListener(null);
        boolean isCompleted = task.isCompleted();
        holder.chkComplete.setChecked(isCompleted);

        holder.btnLinkSessions.setVisibility(View.VISIBLE);
        if (isCompleted) {
            holder.cardTask.getBackground().setTint(Color.parseColor("#D6D6D6"));
            holder.txtStatusBadge.setText("Completed");
            holder.txtStatusBadge.getBackground().setTint(Color.parseColor("#757575"));
            holder.txtTaskTitle.setPaintFlags(holder.txtTaskTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.cardTask.getBackground().setTint(Color.parseColor("#9AC8ED"));
            holder.txtStatusBadge.setText("In Progress");
            holder.txtStatusBadge.getBackground().setTint(Color.parseColor("#4CAF50"));
            holder.txtTaskTitle.setPaintFlags(holder.txtTaskTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
        }

        holder.btnLinkSessions.setOnClickListener(v -> {
            if (listener != null) {
                listener.onLinkSessions(task);
            }
        });

        holder.chkComplete.setOnCheckedChangeListener((buttonView, checked) -> {
            if (listener != null) {
                listener.onStatusChanged(task, checked);
            }
        });

        holder.btnEditTask.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditTask(task);
            }
        });

        holder.btnDeleteTask.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeleteTask(task);
            }
        });
    }

    @Override
    public int getItemCount() {
        return taskList.size();
    }

    public static class TaskViewHolder extends RecyclerView.ViewHolder {
        ConstraintLayout cardTask;
        View colorIndicator;
        TextView txtTaskTitle, txtTaskDescription, txtDateRange, txtSessionsCount, txtStatusBadge;
        CheckBox chkComplete;
        ImageButton btnLinkSessions, btnEditTask, btnDeleteTask;

        public TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            cardTask = itemView.findViewById(R.id.cardTask);
            colorIndicator = itemView.findViewById(R.id.colorIndicator);
            txtTaskTitle = itemView.findViewById(R.id.txtTaskTitle);
            txtTaskDescription = itemView.findViewById(R.id.txtTaskDescription);
            txtDateRange = itemView.findViewById(R.id.txtDateRange);
            txtSessionsCount = itemView.findViewById(R.id.txtSessionsCount);
            txtStatusBadge = itemView.findViewById(R.id.txtStatusBadge);
            chkComplete = itemView.findViewById(R.id.chkComplete);
            btnLinkSessions = itemView.findViewById(R.id.btnLinkSessions);
            btnEditTask = itemView.findViewById(R.id.btnEditTask);
            btnDeleteTask = itemView.findViewById(R.id.btnDeleteTask);
        }
    }
}
