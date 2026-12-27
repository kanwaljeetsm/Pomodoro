package com.kanwaljeetsm.pomodoro;

import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@RequiresApi(api = Build.VERSION_CODES.O)
public class Tasks extends AppCompatActivity implements RecyclerAdapterTasks.OnTaskActionListener {

    private RecyclerView recyclerTasks;
    private TextView txtEmptyTasks;
    private FloatingActionButton fabAddTask;
    private RecyclerAdapterTasks adapter;
    private List<Task> taskList = new ArrayList<>();
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_tasks);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        recyclerTasks = findViewById(R.id.recyclerTasks);
        txtEmptyTasks = findViewById(R.id.txtEmptyTasks);
        fabAddTask = findViewById(R.id.fabAddTask);

        recyclerTasks.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerAdapterTasks(this, taskList, this);
        recyclerTasks.setAdapter(adapter);

        fabAddTask.setOnClickListener(v -> showAddEditTaskDialog(null));

        loadTasks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasks();
    }

    private void loadTasks() {
        taskList.clear();
        taskList.addAll(TaskStorage.loadTasks(this));
        adapter.updateSessionCounts();
        checkEmptyState();
    }

    private void checkEmptyState() {
        if (taskList.isEmpty()) {
            txtEmptyTasks.setVisibility(View.VISIBLE);
            recyclerTasks.setVisibility(View.GONE);
        } else {
            txtEmptyTasks.setVisibility(View.GONE);
            recyclerTasks.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onEditTask(Task task) {
        showAddEditTaskDialog(task);
    }

    @Override
    public void onDeleteTask(Task task) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Delete Task")
                .setMessage("Are you sure you want to delete '" + task.getTitle() + "'?")
                .setPositiveButton("Delete", (d, which) -> {
                    TaskStorage.deleteTask(this, task.getId());
                    loadTasks();
                    Toast.makeText(this, "Task deleted", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
            Button posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            Button negBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);

            if (isDark) {
                if (posBtn != null) posBtn.setTextColor(Color.parseColor("#FF5252"));
                if (negBtn != null) negBtn.setTextColor(Color.parseColor("#B0BEC5"));
            } else {
                if (posBtn != null) posBtn.setTextColor(Color.parseColor("#F44336"));
                if (negBtn != null) negBtn.setTextColor(Color.parseColor("#757575"));
            }
        });
        dialog.show();
    }

    @Override
    public void onStatusChanged(Task task, boolean isCompleted) {
        task.setStatus(isCompleted ? Task.STATUS_COMPLETED : Task.STATUS_IN_PROGRESS);
        TaskStorage.updateTask(this, task);
        loadTasks();
    }

    @Override
    public void onLinkSessions(Task task) {
        showLinkSessionsDialog(task);
    }

    private void showLinkSessionsDialog(Task task) {
        List<DataActivityHistory> historyList = HistoryStorage.loadHistory(this);
        if (historyList.isEmpty()) {
            Toast.makeText(this, "No completed sessions found in history", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] items = new String[historyList.size()];
        boolean[] checkedItems = new boolean[historyList.size()];

        for (int i = 0; i < historyList.size(); i++) {
            DataActivityHistory item = historyList.get(i);
            String dateStr = item.getActivityDate() != null ? item.getActivityDate().format(dateFormatter) : "";
            String timeStr = item.getStartTime() != null ? item.getStartTime().toString().replaceAll("\\..*", "") : "";
            String notesStr = item.getNotes() != null ? item.getNotes() : "";

            StringBuilder sb = new StringBuilder();
            sb.append(notesStr).append("\n").append(dateStr).append(" - ").append(timeStr);

            if (task.getId().equals(item.getTaskId())) {
                checkedItems[i] = true;
            } else if (item.getTaskTitle() != null && !item.getTaskTitle().isEmpty()) {
                sb.append("\n[Linked: ").append(item.getTaskTitle()).append("]");
            }

            items[i] = sb.toString();
        }

        boolean isReadOnly = task.isCompleted();
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isReadOnly ? "View Sessions for '" + task.getTitle() + "'" : "Link Sessions to '" + task.getTitle() + "'");
        builder.setMultiChoiceItems(items, checkedItems, (dialog, which, isChecked) -> {
            if (isReadOnly) {
                ((AlertDialog) dialog).getListView().setItemChecked(which, checkedItems[which]);
            } else {
                checkedItems[which] = isChecked;
            }
        });

        if (isReadOnly) {
            builder.setPositiveButton("Close", null);
        } else {
            builder.setPositiveButton("Save Links", (dialog, which) -> {
                List<Integer> selectedIndices = new ArrayList<>();
                for (int i = 0; i < checkedItems.length; i++) {
                    if (checkedItems[i]) {
                        selectedIndices.add(i);
                    }
                }
                HistoryStorage.linkSessionsToTask(this, selectedIndices, task);
                loadTasks();
                Toast.makeText(this, "Sessions updated for task", Toast.LENGTH_SHORT).show();
            });
            builder.setNegativeButton("Cancel", null);
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
            Button posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            Button negBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);

            if (isDark) {
                if (posBtn != null) posBtn.setTextColor(Color.parseColor("#64B5F6"));
                if (negBtn != null) negBtn.setTextColor(Color.parseColor("#B0BEC5"));
            } else {
                if (posBtn != null) posBtn.setTextColor(Color.parseColor("#2196F3"));
                if (negBtn != null) negBtn.setTextColor(Color.parseColor("#757575"));
            }
        });
        dialog.show();

        if (isReadOnly && dialog.getListView() != null) {
            ListView listView = dialog.getListView();
            listView.setOnTouchListener(new View.OnTouchListener() {
                private float startX;
                private float startY;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            startX = event.getX();
                            startY = event.getY();
                            break;
                        case MotionEvent.ACTION_UP:
                            float deltaX = Math.abs(event.getX() - startX);
                            float deltaY = Math.abs(event.getY() - startY);
                            if (deltaX < 15 && deltaY < 15) {
                                return true;
                            }
                            break;
                    }
                    return false;
                }
            });
        }
    }

    private void applyDialogTheme(View view) {
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;

        TextView txtDialogHeader = view.findViewById(R.id.txtDialogHeader);
        TextView lblTitle = view.findViewById(R.id.lblTitle);
        TextView lblDesc = view.findViewById(R.id.lblDesc);
        TextView lblStartDate = view.findViewById(R.id.lblStartDate);
        TextView lblEndDate = view.findViewById(R.id.lblEndDate);
        TextView lblStatus = view.findViewById(R.id.lblStatus);
        TextView lblColor = view.findViewById(R.id.lblColor);
        EditText edtTaskTitle = view.findViewById(R.id.edtTaskTitle);
        EditText edtTaskDescription = view.findViewById(R.id.edtTaskDescription);
        RadioButton rbInProgress = view.findViewById(R.id.rbInProgress);
        RadioButton rbCompleted = view.findViewById(R.id.rbCompleted);
        Button btnStartDate = view.findViewById(R.id.btnStartDate);
        Button btnEndDate = view.findViewById(R.id.btnEndDate);
        Button btnCancelTask = view.findViewById(R.id.btnCancelTask);

        if (isDark) {
            view.setBackgroundColor(Color.parseColor("#1E1E24"));
            if (txtDialogHeader != null) txtDialogHeader.setTextColor(Color.WHITE);
            if (lblTitle != null) lblTitle.setTextColor(Color.parseColor("#64B5F6"));
            if (lblDesc != null) lblDesc.setTextColor(Color.parseColor("#64B5F6"));
            if (lblStartDate != null) lblStartDate.setTextColor(Color.parseColor("#64B5F6"));
            if (lblEndDate != null) lblEndDate.setTextColor(Color.parseColor("#64B5F6"));
            if (lblStatus != null) lblStatus.setTextColor(Color.parseColor("#64B5F6"));
            if (lblColor != null) lblColor.setTextColor(Color.parseColor("#64B5F6"));

            if (edtTaskTitle != null) {
                edtTaskTitle.setTextColor(Color.WHITE);
                edtTaskTitle.setHintTextColor(Color.parseColor("#888888"));
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(24f);
                bg.setColor(Color.parseColor("#2A2B32"));
                bg.setStroke(2, Color.parseColor("#444444"));
                edtTaskTitle.setBackground(bg);
            }

            if (edtTaskDescription != null) {
                edtTaskDescription.setTextColor(Color.WHITE);
                edtTaskDescription.setHintTextColor(Color.parseColor("#888888"));
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(24f);
                bg.setColor(Color.parseColor("#2A2B32"));
                bg.setStroke(2, Color.parseColor("#444444"));
                edtTaskDescription.setBackground(bg);
            }

            if (rbInProgress != null) rbInProgress.setTextColor(Color.WHITE);
            if (rbCompleted != null) rbCompleted.setTextColor(Color.WHITE);

            if (btnStartDate != null) {
                btnStartDate.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#2A2E3D")));
                btnStartDate.setTextColor(Color.WHITE);
            }

            if (btnEndDate != null) {
                btnEndDate.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#2A2E3D")));
                btnEndDate.setTextColor(Color.WHITE);
            }

            if (btnCancelTask != null) btnCancelTask.setTextColor(Color.parseColor("#B0BEC5"));
        }
    }

    public void showAddEditTaskDialog(Task taskToEdit) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_task, null);
        builder.setView(view);

        applyDialogTheme(view);

        TextView txtDialogHeader = view.findViewById(R.id.txtDialogHeader);
        EditText edtTaskTitle = view.findViewById(R.id.edtTaskTitle);
        EditText edtTaskDescription = view.findViewById(R.id.edtTaskDescription);
        Button btnStartDate = view.findViewById(R.id.btnStartDate);
        Button btnEndDate = view.findViewById(R.id.btnEndDate);
        RadioGroup rgStatus = view.findViewById(R.id.rgStatus);
        RadioButton rbInProgress = view.findViewById(R.id.rbInProgress);
        RadioButton rbCompleted = view.findViewById(R.id.rbCompleted);
        Button btnCancelTask = view.findViewById(R.id.btnCancelTask);
        Button btnSaveTask = view.findViewById(R.id.btnSaveTask);

        final String[] colors = new String[]{
                "#2196F3", "#4CAF50", "#F44336", "#FF9800",
                "#9C27B0", "#00BCD4", "#E91E63", "#607D8B"
        };
        final View[] colorViews = new View[]{
                view.findViewById(R.id.colorBlue),
                view.findViewById(R.id.colorGreen),
                view.findViewById(R.id.colorRed),
                view.findViewById(R.id.colorOrange),
                view.findViewById(R.id.colorPurple),
                view.findViewById(R.id.colorTeal),
                view.findViewById(R.id.colorPink),
                view.findViewById(R.id.colorGrey)
        };
        final View[] colorBgs = new View[]{
                view.findViewById(R.id.colorBlueBg),
                view.findViewById(R.id.colorGreenBg),
                view.findViewById(R.id.colorRedBg),
                view.findViewById(R.id.colorOrangeBg),
                view.findViewById(R.id.colorPurpleBg),
                view.findViewById(R.id.colorTealBg),
                view.findViewById(R.id.colorPinkBg),
                view.findViewById(R.id.colorGreyBg)
        };
        final View[] checkViews = new View[]{
                view.findViewById(R.id.checkBlue),
                view.findViewById(R.id.checkGreen),
                view.findViewById(R.id.checkRed),
                view.findViewById(R.id.checkOrange),
                view.findViewById(R.id.checkPurple),
                view.findViewById(R.id.checkTeal),
                view.findViewById(R.id.checkPink),
                view.findViewById(R.id.checkGrey)
        };

        final String[] selectedColor = new String[]{taskToEdit != null ? taskToEdit.getColorCode() : "#2196F3"};
        final LocalDate[] startDate = new LocalDate[]{taskToEdit != null && taskToEdit.getStartDate() != null ? taskToEdit.getStartDate() : LocalDate.now()};
        final LocalDate[] endDate = new LocalDate[]{taskToEdit != null && taskToEdit.getExpectedEndDate() != null ? taskToEdit.getExpectedEndDate() : LocalDate.now().plusDays(7)};

        Runnable updateColorSelectionUI = () -> {
            for (int i = 0; i < colors.length; i++) {
                GradientDrawable drawable = new GradientDrawable();
                drawable.setShape(GradientDrawable.RECTANGLE);
                drawable.setCornerRadius(30f);
                int baseColor = Color.parseColor(colors[i]);
                if (colors[i].equalsIgnoreCase(selectedColor[0])) {
                    float[] hsv = new float[3];
                    Color.colorToHSV(baseColor, hsv);
                    hsv[2] *= 0.65f;
                    drawable.setColor(Color.HSVToColor(hsv));
                    drawable.setStroke(8, Color.BLACK);
                    checkViews[i].setVisibility(View.VISIBLE);
                } else {
                    drawable.setColor(baseColor);
                    checkViews[i].setVisibility(View.GONE);
                }
                colorBgs[i].setBackground(drawable);
            }
        };

        for (int i = 0; i < colors.length; i++) {
            final int index = i;
            colorViews[i].setOnClickListener(v -> {
                selectedColor[0] = colors[index];
                updateColorSelectionUI.run();
            });
        }
        updateColorSelectionUI.run();

        btnStartDate.setText(startDate[0].format(dateFormatter));
        btnEndDate.setText(endDate[0].format(dateFormatter));

        btnStartDate.setOnClickListener(v -> {
            DatePickerDialog dpd = new DatePickerDialog(this, (view1, year, month, dayOfMonth) -> {
                startDate[0] = LocalDate.of(year, month + 1, dayOfMonth);
                btnStartDate.setText(startDate[0].format(dateFormatter));
            }, startDate[0].getYear(), startDate[0].getMonthValue() - 1, startDate[0].getDayOfMonth());
            dpd.show();
        });

        btnEndDate.setOnClickListener(v -> {
            DatePickerDialog dpd = new DatePickerDialog(this, (view1, year, month, dayOfMonth) -> {
                endDate[0] = LocalDate.of(year, month + 1, dayOfMonth);
                btnEndDate.setText(endDate[0].format(dateFormatter));
            }, endDate[0].getYear(), endDate[0].getMonthValue() - 1, endDate[0].getDayOfMonth());
            dpd.show();
        });

        if (taskToEdit != null) {
            txtDialogHeader.setText("Edit Task");
            edtTaskTitle.setText(taskToEdit.getTitle());
            edtTaskDescription.setText(taskToEdit.getDescription());
            if (taskToEdit.isCompleted()) {
                rbCompleted.setChecked(true);
            } else {
                rbInProgress.setChecked(true);
            }
        } else {
            txtDialogHeader.setText("Create New Task");
            rbInProgress.setChecked(true);
        }

        AlertDialog dialog = builder.create();

        btnCancelTask.setOnClickListener(v -> dialog.dismiss());

        btnSaveTask.setOnClickListener(v -> {
            String title = edtTaskTitle.getText().toString().trim();
            if (title.isEmpty()) {
                edtTaskTitle.setError("Title is required");
                return;
            }

            String description = edtTaskDescription.getText().toString().trim();
            String status = rbCompleted.isChecked() ? Task.STATUS_COMPLETED : Task.STATUS_IN_PROGRESS;

            if (taskToEdit != null) {
                taskToEdit.setTitle(title);
                taskToEdit.setDescription(description);
                taskToEdit.setStartDate(startDate[0]);
                taskToEdit.setExpectedEndDate(endDate[0]);
                taskToEdit.setColorCode(selectedColor[0]);
                taskToEdit.setStatus(status);
                TaskStorage.updateTask(this, taskToEdit);
                Toast.makeText(this, "Task updated", Toast.LENGTH_SHORT).show();
            } else {
                Task newTask = new Task(title, description, startDate[0], endDate[0], selectedColor[0]);
                newTask.setStatus(status);
                TaskStorage.addTask(this, newTask);
                Toast.makeText(this, "Task created", Toast.LENGTH_SHORT).show();
            }

            dialog.dismiss();
            loadTasks();
        });

        dialog.show();
    }
}
