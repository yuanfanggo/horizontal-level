package com.yuanfanggo.horizontallevel;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public final class MainActivity extends Activity implements SensorEventListener {
    private static final int BACKGROUND = 0xff101b25;
    private static final int SURFACE = 0xff192936;
    private static final int MUTED = 0xffa9beca;
    private static final int ACCENT = 0xff79e4c4;
    private SensorManager sensors;
    private Sensor sensor;
    private boolean usingAccelerometer;
    private SharedPreferences preferences;
    private float nx, ny, nz;
    private double x, y, z;
    private long lastTimestamp;
    private boolean hasReading;
    private TextView total, side, length, status;
    private Button zero, reset;
    private Bubble bubble;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences("level", MODE_PRIVATE);
        nx = preferences.getFloat("x", 0);
        ny = preferences.getFloat("y", 0);
        nz = preferences.getFloat("z", 1);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (sensor == null) {
            sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        usingAccelerometer = sensor != null && sensor.getType() == Sensor.TYPE_ACCELEROMETER;
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bounds = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bounds.left, bounds.top, bounds.right, bounds.bottom);
            }
            return insets;
        });

        LinearLayout column = new LinearLayout(this);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(column);
        column.addView(label("水平角度仪", 24, Color.WHITE, true));
        addSpaced(column, label("将手机屏幕朝上，平放在待测表面", 14, MUTED, false), 8, -2);
        addSpaced(column, label("总倾角", 14, MUTED, false), 24, -2);
        total = label("—", 64, ACCENT, true);
        column.addView(total);
        status = label("正在等待传感器数据", 14, MUTED, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(status);

        bubble = new Bubble(this);
        bubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addSpaced(column, bubble, 14, dp(228));

        LinearLayout readings = new LinearLayout(this);
        readings.setBaselineAligned(false);
        side = addReading(readings, "左右倾角");
        length = addReading(readings, "前后倾角");
        addSpaced(column, readings, 12, -2);

        LinearLayout actions = new LinearLayout(this);
        zero = new Button(this);
        zero.setText("设为零点");
        zero.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        zero.setTextColor(BACKGROUND);
        zero.setOnClickListener(view -> calibrate());
        zero.setEnabled(false);
        actions.addView(zero, new LinearLayout.LayoutParams(0, dp(52), 1));
        reset = new Button(this);
        reset.setText("恢复默认");
        reset.setBackgroundTintList(ColorStateList.valueOf(SURFACE));
        reset.setTextColor(Color.WHITE);
        reset.setOnClickListener(view -> {
            nx = ny = 0;
            nz = 1;
            preferences.edit().clear().apply();
            updateReading();
        });
        LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(0, dp(52), 1);
        resetParams.leftMargin = dp(8);
        actions.addView(reset, resetParams);
        addSpaced(column, actions, 16, -2);
        setContentView(scroll);
        updateReading();
    }

    private TextView addReading(LinearLayout row, String name) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(8), dp(10), dp(8), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(SURFACE);
        background.setCornerRadius(dp(16));
        card.setBackground(background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (row.getChildCount() > 0) params.leftMargin = dp(8);
        row.addView(card, params);
        TextView heading = label(name, 13, MUTED, false);
        TextView value = label("—", 25, Color.WHITE, true);
        heading.setLabelFor(value.getId());
        card.addView(heading);
        card.addView(value);
        return value;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setId(View.generateViewId());
        view.setGravity(Gravity.CENTER);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private void addSpaced(LinearLayout parent, View child, int margin, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, height);
        params.topMargin = dp(margin);
        parent.addView(child, params);
    }

    @Override protected void onResume() {
        super.onResume();
        if (sensor != null && !sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)) {
            status.setText("无法启动倾角传感器");
        }
    }

    @Override protected void onPause() {
        sensors.unregisterListener(this);
        lastTimestamp = 0;
        hasReading = false;
        updateReading();
        super.onPause();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        float[] values = event.values;
        double magnitude = Math.hypot(Math.hypot(values[0], values[1]), values[2]);
        if (Double.isNaN(magnitude) || Double.isInfinite(magnitude) || magnitude < 1) return;
        double elapsed = (event.timestamp - lastTimestamp) * 1e-9;
        double weight = !usingAccelerometer || lastTimestamp == 0
                ? 1 : 1 - Math.exp(-elapsed / 0.22);
        x += weight * (values[0] - x);
        y += weight * (values[1] - y);
        z += weight * (values[2] - z);
        lastTimestamp = event.timestamp;
        hasReading = true;
        updateReading();
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void calibrate() {
        if (!hasReading || LevelMath.tilt(x, y, z) > 15 || z <= 0) return;
        double magnitude = Math.hypot(Math.hypot(x, y), z);
        nx = (float) (x / magnitude);
        ny = (float) (y / magnitude);
        nz = (float) (z / magnitude);
        preferences.edit().putFloat("x", nx).putFloat("y", ny).putFloat("z", nz).apply();
        updateReading();
    }

    private void updateReading() {
        reset.setEnabled(preferences.contains("z"));
        boolean usable = hasReading && z >= 0;
        zero.setEnabled(usable && z > 0 && LevelMath.tilt(x, y, z) <= 15);
        if (!usable) {
            total.setText("—");
            side.setText("—");
            length.setText("—");
            bubble.update(0, 0, false);
            setStatus(sensor == null ? "此设备没有可用的倾角传感器"
                    : hasReading ? "请将手机屏幕朝上" : "正在等待传感器数据");
            return;
        }
        double[] reference = LevelMath.referenceFrame(x, y, z, nx, ny, nz);
        double xAngle = LevelMath.axis(reference[0], reference[1], reference[2]);
        double yAngle = LevelMath.axis(reference[1], reference[0], reference[2]);
        double tilt = LevelMath.tilt(reference[0], reference[1], reference[2]);
        total.setText(angle(tilt));
        side.setText(angle(xAngle));
        length.setText(angle(yAngle));
        String mode = preferences.contains("z") ? "自定义零点" : "默认零点";
        setStatus(mode + (tilt <= 0.5 ? " · 已找平" : " · 测量中"));
        bubble.update(xAngle, -yAngle, true);
    }

    private void setStatus(String message) {
        if (!message.contentEquals(status.getText())) status.setText(message);
    }

    private static String angle(double degrees) {
        double rounded = Math.round(degrees * 10) / 10.0;
        return String.format(Locale.ROOT, "%.1f°", rounded);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class Bubble extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private double horizontal, vertical;
        private boolean active;

        Bubble(Context context) { super(context); }

        void update(double horizontal, double vertical, boolean active) {
            this.horizontal = horizontal;
            this.vertical = vertical;
            this.active = active;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(cx, cy) - dp(8);
            if (radius <= 0) return;
            paint.setColor(SURFACE);
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setColor(0xff3b5665);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            canvas.drawCircle(cx, cy, radius, paint);
            canvas.drawCircle(cx, cy, radius * 0.67f, paint);
            canvas.drawCircle(cx, cy, radius * 0.34f, paint);
            canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
            canvas.drawLine(cx, cy - radius, cx, cy + radius, paint);
            paint.setStyle(Paint.Style.FILL);
            if (active) {
                double scale = (radius - dp(19)) / Math.max(15, Math.hypot(horizontal, vertical));
                float bubbleX = cx + (float) (horizontal * scale);
                float bubbleY = cy + (float) (vertical * scale);
                paint.setColor(ACCENT);
                canvas.drawCircle(bubbleX, bubbleY, dp(12), paint);
                paint.setColor(BACKGROUND);
                canvas.drawCircle(bubbleX, bubbleY, dp(3), paint);
            }
        }
    }
}
