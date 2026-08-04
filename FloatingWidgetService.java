package com.mk.autoaccept;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;

public class FloatingWidgetService extends Service {

    private WindowManager mWindowManager;
    private View mFloatingWidget;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mFloatingWidget = LayoutInflater.from(this).inflate(R.layout.floating_widget, null);

        final WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY :
                        WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = 100;
        params.y = 100;

        mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        mWindowManager.addView(mFloatingWidget, params);

        final View rootContainer = mFloatingWidget.findViewById(R.id.root_container);
        final Switch swService = mFloatingWidget.findViewById(R.id.sw_service_onoff);
        final RadioGroup rgMode = mFloatingWidget.findViewById(R.id.rg_mode);
        final SeekBar sbOpacity = mFloatingWidget.findViewById(R.id.sb_opacity);
        final SharedPreferences prefs = getSharedPreferences("MK_PREFS", MODE_PRIVATE);

        // Initial settings
        swService.setChecked(prefs.getBoolean("service_enabled", true));
        if (prefs.getBoolean("auto_mode", true)) {
            rgMode.check(R.id.rb_auto);
        } else {
            rgMode.check(R.id.rb_semi);
        }
        int initialOpacity = prefs.getInt("opacity", 80);
        sbOpacity.setProgress(initialOpacity);
        rootContainer.setAlpha(initialOpacity / 100f);

        // Listeners
        swService.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("service_enabled", isChecked).apply();
        });

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            prefs.edit().putBoolean("auto_mode", checkedId == R.id.rb_auto).apply();
        });

        sbOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                rootContainer.setAlpha(progress / 100f);
                prefs.edit().putInt("opacity", progress).apply();
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        mFloatingWidget.findViewById(R.id.close_btn).setOnClickListener(v -> stopSelf());

        // Dragging logic
        mFloatingWidget.findViewById(R.id.root_container).setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = initialX + (int) (event.getRawX() - initialTouchX);
                        params.y = initialY + (int) (event.getRawY() - initialTouchY);
                        mWindowManager.updateViewLayout(mFloatingWidget, params);
                        return true;
                }
                return false;
            }
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mFloatingWidget != null) mWindowManager.removeView(mFloatingWidget);
    }
}
