package com.kanwaljeetsm.pomodoro;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.DatePickerDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.uzairiqbal.circulartimerview.CircularTimerView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private Context context = MainActivity.this;
    private ImageView appDrawLogo;
    private ConstraintLayout main;
    private Button btnStart, btnEnd;
    private EditText edtSessionName;
    private CircularTimerView circularTimerView;
    private Spinner spnTasks;
    private View selectedTaskColorDot;
    private SharedPreferences sharedPref;
    SharedPreferences.Editor editor;
    private boolean isDark;
    private static final int PERMISSION_REQUEST_CODE = 100;

    private List<Task> activeTasks = new ArrayList<>();
    private Task selectedTask = null;

    private final BroadcastReceiver timerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (TimerService.ACTION_TIMER_TICK.equals(action) || TimerService.ACTION_STATUS_RESPONSE.equals(action)) {
                long timeLeft = intent.getLongExtra(TimerService.EXTRA_TIME_LEFT, 0);
                String type = intent.getStringExtra(TimerService.EXTRA_TIMER_TYPE);
                boolean isRunning = intent.getBooleanExtra(TimerService.EXTRA_IS_RUNNING, false);
                if (isRunning) {
                    updateUI(timeLeft, type);
                } else {
                    resetUI();
                }
            } else if (TimerService.ACTION_TIMER_FINISHED.equals(action)) {
                resetUI();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        appDrawLogo = findViewById(R.id.appDrawLogo);
        main = findViewById(R.id.main);
        btnStart = findViewById(R.id.btnStart);
        btnEnd = findViewById(R.id.btnEnd);
        circularTimerView = findViewById(R.id.progress_circular);
        edtSessionName = findViewById(R.id.edtSessionName);
        spnTasks = findViewById(R.id.spnTasks);
        selectedTaskColorDot = findViewById(R.id.selectedTaskColorDot);

        int nightModeFlags = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;

        sharedPref = getSharedPreferences("SessionName", Context.MODE_PRIVATE);
        editor = sharedPref.edit();

        if (isMyServiceRunning(TimerService.class)) {
            btnStart.setVisibility(GONE);
            btnEnd.setVisibility(VISIBLE);
            spnTasks.setEnabled(false);
        }

        if (btnEnd.getVisibility() == VISIBLE) {
            edtSessionName.setText(sharedPref.getString("session_name", ""));
        }

        themeSettings();
        setupTaskSpinner();

        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                checkPermissionAndStart();
            }
        });

        btnEnd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                stopTimerService();
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupTaskSpinner();
    }

    private void setupTaskSpinner() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }

        activeTasks.clear();
        List<Task> allTasks = TaskStorage.loadTasks(this);
        for (Task t : allTasks) {
            if (!t.isCompleted()) {
                activeTasks.add(t);
            }
        }

        List<String> spinnerOptions = new ArrayList<>();
        spinnerOptions.add("Select Task (if any)");
        for (Task t : activeTasks) {
            spinnerOptions.add(t.getTitle());
        }
        spinnerOptions.add("+ Create New Task");

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, spinnerOptions);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnTasks.setAdapter(spinnerAdapter);

        if (selectedTask != null) {
            int foundPos = -1;
            for (int i = 0; i < activeTasks.size(); i++) {
                if (activeTasks.get(i).getId().equals(selectedTask.getId())) {
                    foundPos = i + 1;
                    break;
                }
            }
            if (foundPos != -1) {
                spnTasks.setSelection(foundPos);
            } else {
                selectedTask = null;
                spnTasks.setSelection(0);
            }
        }

        spnTasks.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    selectedTask = null;
                    selectedTaskColorDot.setVisibility(GONE);
                } else if (position == spinnerOptions.size() - 1) {
                    spnTasks.setSelection(0);
                    showInlineCreateTaskDialog();
                } else {
                    selectedTask = activeTasks.get(position - 1);
                    selectedTaskColorDot.setVisibility(VISIBLE);
                    int color = Color.parseColor("#2196F3");
                    try {
                        if (selectedTask.getColorCode() != null) {
                            color = Color.parseColor(selectedTask.getColorCode());
                        }
                    } catch (Exception e) {
                        color = Color.parseColor("#2196F3");
                    }
                    selectedTaskColorDot.getBackground().setTint(color);
                    edtSessionName.setText(selectedTask.getTitle());
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedTask = null;
                selectedTaskColorDot.setVisibility(GONE);
            }
        });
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

    private void showInlineCreateTaskDialog() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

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

        txtDialogHeader.setText("Create New Task");
        rbInProgress.setChecked(true);

        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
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

        final String[] selectedColor = new String[]{"#2196F3"};
        final LocalDate[] startDate = new LocalDate[]{LocalDate.now()};
        final LocalDate[] endDate = new LocalDate[]{LocalDate.now().plusDays(7)};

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
                    checkViews[i].setVisibility(VISIBLE);
                } else {
                    drawable.setColor(baseColor);
                    checkViews[i].setVisibility(GONE);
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

            Task newTask = new Task(title, description, startDate[0], endDate[0], selectedColor[0]);
            newTask.setStatus(status);
            TaskStorage.addTask(this, newTask);
            Toast.makeText(this, "Task created", Toast.LENGTH_SHORT).show();

            selectedTask = newTask;
            dialog.dismiss();
            setupTaskSpinner();
        });

        dialog.show();
    }

    private void checkPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST_CODE);
            } else {
                startTimerService();
            }
        } else {
            startTimerService();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startTimerService();
            } else {
                Toast.makeText(this, R.string.strNotificationPopup, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void startTimerService() {
        Intent intent = new Intent(this, TimerService.class);
        intent.setAction("START_WORK");
        intent.putExtra("SESSION_NAME", edtSessionName.getText().toString());
        if (selectedTask != null) {
            intent.putExtra("TASK_ID", selectedTask.getId());
            intent.putExtra("TASK_TITLE", selectedTask.getTitle());
            intent.putExtra("TASK_COLOR", selectedTask.getColorCode());
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        btnStart.setVisibility(GONE);
        btnEnd.setVisibility(VISIBLE);
        edtSessionName.setEnabled(false);
        spnTasks.setEnabled(false);
    }

    private void stopTimerService() {
        Intent intent = new Intent(this, TimerService.class);
        intent.setAction("STOP_SERVICE");
        startService(intent);
        resetUI();
    }

    private void updateUI(long timeLeft, String type) {
        if (TimerService.TIMER_TYPE_WORK.equals(type)) {
            circularTimerView.setMaxValue(100);
            circularTimerView.setProgress(((float) timeLeft /(60000*25)*100));
            circularTimerView.setText(String.format(Locale.US, "%02d:%02d", timeLeft / 60000, (timeLeft % 60000) / 1000));
            circularTimerView.setBackgroundColor(getResources().getColor(R.color.blue));
        } else {
            circularTimerView.setMaxValue(100);
            circularTimerView.setProgress(((float) timeLeft/(60000*5))*100f);
            circularTimerView.setText(String.format(Locale.US, "%02d:%02d", timeLeft / 60000, (timeLeft % 60000) / 1000));
            circularTimerView.setBackgroundColor(getResources().getColor(R.color.green));
        }
        btnStart.setVisibility(GONE);
        btnEnd.setVisibility(VISIBLE);
        edtSessionName.setEnabled(false);
        spnTasks.setEnabled(false);
    }

    private void resetUI() {
        circularTimerView.setText("25:00");
        circularTimerView.setProgress(100);
        circularTimerView.setBackgroundColor(getResources().getColor(R.color.blue));
        btnStart.setVisibility(VISIBLE);
        btnEnd.setVisibility(GONE);
        edtSessionName.setEnabled(true);
        spnTasks.setEnabled(true);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter();
        filter.addAction(TimerService.ACTION_TIMER_TICK);
        filter.addAction(TimerService.ACTION_TIMER_FINISHED);
        filter.addAction(TimerService.ACTION_STATUS_RESPONSE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timerReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(timerReceiver, filter);
        }

        // Request status update from service after registering receiver to sync UI
        Intent intent = new Intent(this, TimerService.class);
        intent.setAction(TimerService.ACTION_REQUEST_STATUS);
        startService(intent);
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            unregisterReceiver(timerReceiver);
        } catch (Exception e) {
            // Receiver not registered
        }
    }

    private void themeSettings() {
        int nightModeFlags = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;

        if (isDark) {
            appDrawLogo.setImageDrawable(getDrawable(R.drawable.drawpomoblack));
            main.setBackgroundColor(getColor(R.color.blackbg));
            circularTimerView.setProgressColor(getResources().getColor(R.color.white));
            circularTimerView.setProgressBackgroundColor(getResources().getColor(R.color.greycircularbg));
        } else {
            appDrawLogo.setImageDrawable(getDrawable(R.drawable.drawpomo));
            main.setBackgroundColor(getColor(R.color.white));
            circularTimerView.setProgressColor(getResources().getColor(R.color.black));
            circularTimerView.setProgressBackgroundColor(getResources().getColor(R.color.greycircularbg));
        }
    }

    private boolean isMyServiceRunning(Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = AdvertMenu();
        inflater.inflate(R.menu.main_menu, menu);
        if (isDark) {
            menu.findItem(R.id.iconScreenAwake).setIcon(getDrawable(R.drawable.outline_wb_twilight_2_24));
            menu.findItem(R.id.iconActivityHistory).setIcon(getDrawable(R.drawable.baseline_history_24_white));
            menu.findItem(R.id.iconNewTask).setIcon(getDrawable(R.drawable.outline_task_24_white));
        }
        else {
            menu.findItem(R.id.iconScreenAwake).setIcon(getDrawable(R.drawable.outline_wb_twilight_2_24_black));
            menu.findItem(R.id.iconActivityHistory).setIcon(getDrawable(R.drawable.baseline_history_24));
            menu.findItem(R.id.iconNewTask).setIcon(getDrawable(R.drawable.outline_task_24));

        }
        return true;
    }

    private MenuInflater AdvertMenu() {
        return getMenuInflater();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.iconActivityHistory) {
            Intent intent = new Intent(this, ActivityHistory.class);
            startActivity(intent);
            return true;
        }

        if(item.getItemId() == R.id.iconNewTask) {
            Intent intent = new Intent(MainActivity.this, Tasks.class);
            startActivity(intent);
            return true;
        }


        if (item.getItemId() == R.id.iconScreenAwake && main.getKeepScreenOn()) {
            main.setKeepScreenOn(false);
            Toast.makeText(MainActivity.this, R.string.strScreenSleep, Toast.LENGTH_SHORT).show();
            if(isDark) {
                item.setIcon(getDrawable(R.drawable.outline_wb_twilight_2_24));
            }
            else {
                item.setIcon(getDrawable(R.drawable.outline_wb_twilight_2_24_black));
            }
            return true;
        }

        if (item.getItemId() == R.id.iconScreenAwake && !main.getKeepScreenOn()) {
            main.setKeepScreenOn(true);
            Toast.makeText(MainActivity.this, R.string.strScreenAwake, Toast.LENGTH_SHORT).show();
            if(isDark) {
                item.setIcon(getDrawable(R.drawable.baseline_wb_twilight_24));
            }
            else {
                item.setIcon(getDrawable(R.drawable.outline_wb_twilight_24_dark));
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if(btnEnd.getVisibility() == VISIBLE) {
            editor.putString("session_name", edtSessionName.getText().toString());
            editor.apply();
        }
    }
}
