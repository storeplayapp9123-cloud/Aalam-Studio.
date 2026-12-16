package com.aalamstudio.app;

import android.content.Context;
import android.content.res.Configuration;
import android.util.DisplayMetrics;

import androidx.appcompat.app.AppCompatActivity;

/** Jo screen isse extend karegi, uski width 1280dp hogi. */
public class DesktopActivity extends AppCompatActivity {
    @Override
    protected void attachBaseContext(Context base) {
        DisplayMetrics dm = base.getResources().getDisplayMetrics();
        int longSide = Math.max(dm.widthPixels, dm.heightPixels);
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.densityDpi = Math.round(longSide * 160f / 1280f);
        c.fontScale = 1f;
        super.attachBaseContext(base.createConfigurationContext(c));
    }
}
