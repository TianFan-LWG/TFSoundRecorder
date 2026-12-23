package com.tf.soundrecorder;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

/**
 * 设置页：界面语言与录制质量。点击选项立即保存并刷新选中状态。
 */
public class SettingsActivity extends Activity {

    private View rowLanguageSystem;
    private View rowLanguageZh;
    private View rowLanguageEn;
    private View rowQualityStandard;
    private View rowQualityHigh;
    private View rowQualityCompact;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        rowLanguageSystem = findViewById(R.id.row_language_system);
        rowLanguageZh = findViewById(R.id.row_language_zh);
        rowLanguageEn = findViewById(R.id.row_language_en);
        rowQualityStandard = findViewById(R.id.row_quality_standard);
        rowQualityHigh = findViewById(R.id.row_quality_high);
        rowQualityCompact = findViewById(R.id.row_quality_compact);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        rowLanguageSystem.setOnClickListener(v -> onLanguageSelected(Prefs.LANGUAGE_SYSTEM));
        rowLanguageZh.setOnClickListener(v -> onLanguageSelected(Prefs.LANGUAGE_ZH));
        rowLanguageEn.setOnClickListener(v -> onLanguageSelected(Prefs.LANGUAGE_EN));

        rowQualityStandard.setOnClickListener(v -> onQualitySelected(Prefs.QUALITY_STANDARD));
        rowQualityHigh.setOnClickListener(v -> onQualitySelected(Prefs.QUALITY_HIGH));
        rowQualityCompact.setOnClickListener(v -> onQualitySelected(Prefs.QUALITY_COMPACT));

        refreshLanguageRows();
        refreshQualityRows();
    }

    private void onLanguageSelected(String language) {
        if (language.equals(Prefs.language(this))) {
            return;
        }
        LocaleHelper.apply(this, language);
        if (Build.VERSION.SDK_INT < 33) {
            // 高版本由系统托管语言，会自动重建界面
            recreate();
        }
    }

    private void onQualitySelected(int quality) {
        Prefs.setQuality(this, quality);
        refreshQualityRows();
    }

    private void refreshLanguageRows() {
        String language = Prefs.language(this);
        setRowSelected(rowLanguageSystem, Prefs.LANGUAGE_SYSTEM.equals(language));
        setRowSelected(rowLanguageZh, Prefs.LANGUAGE_ZH.equals(language));
        setRowSelected(rowLanguageEn, Prefs.LANGUAGE_EN.equals(language));
    }

    private void refreshQualityRows() {
        int quality = Prefs.quality(this);
        setRowSelected(rowQualityStandard, quality == Prefs.QUALITY_STANDARD);
        setRowSelected(rowQualityHigh, quality == Prefs.QUALITY_HIGH);
        setRowSelected(rowQualityCompact, quality == Prefs.QUALITY_COMPACT);
    }

    private void setRowSelected(View row, boolean selected) {
        row.setSelected(selected);
        View check = row.findViewById(R.id.check);
        if (check != null) {
            check.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }
    }
}
