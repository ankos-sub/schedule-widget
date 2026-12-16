package com.example.schedulewidget

import android.app.Activity
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class WidgetConfigActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var selectedHour = 14
    private var selectedMinute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        setContentView(R.layout.activity_config)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val etClass = findViewById<EditText>(R.id.et_class_name)
        val tvTime = findViewById<TextView>(R.id.tv_switch_time)
        val btnSave = findViewById<Button>(R.id.btn_save)

        val prefs = getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
        etClass.setText(prefs.getString("class_$appWidgetId", "9А"))
        selectedHour = prefs.getInt("hour_$appWidgetId", 14)
        selectedMinute = prefs.getInt("minute_$appWidgetId", 0)
        tvTime.text = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)

        tvTime.setOnClickListener {
            TimePickerDialog(this, { _, hour, minute ->
                selectedHour = hour
                selectedMinute = minute
                tvTime.text = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
            }, selectedHour, selectedMinute, true).show()
        }

        btnSave.setOnClickListener {
            val className = etClass.text.toString().trim().ifEmpty { "9А" }
            prefs.edit()
                .putString("class_$appWidgetId", className)
                .putInt("hour_$appWidgetId", selectedHour)
                .putInt("minute_$appWidgetId", selectedMinute)
                .apply()

            val updateIntent = Intent(this, ScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
            }
            sendBroadcast(updateIntent)

            val resultValue = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }
}
