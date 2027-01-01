package com.fongmi.android.tv.ui.fragment;

import android.graphics.Bitmap;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.Setting;
import com.fongmi.android.tv.databinding.FragmentSettingCustomBinding;
import com.fongmi.android.tv.event.RefreshEvent;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.ui.custom.ColorPaletteView;
import com.fongmi.android.tv.utils.FileUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.LanguageUtil;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Util;
import com.github.catvod.utils.Shell;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;

public class SettingCustomFragment extends BaseFragment {

    private FragmentSettingCustomBinding mBinding;
    private String[] size;
    private String[] lang;
    private String[] configCache;
    private String[] background;

    public static SettingCustomFragment newInstance() {
        return new SettingCustomFragment();
    }

    private String getSwitch(boolean value) {
        return getString(value ? R.string.setting_on : R.string.setting_off);
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentSettingCustomBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        mBinding.sizeText.setText((size = ResUtil.getStringArray(R.array.select_size))[Setting.getSize()]);
        mBinding.backgroundText.setText(getBackgroundText());
        mBinding.coverBackgroundText.setText(getCoverBackgroundText());
        mBinding.speedText.setText(getSpeedText());
        mBinding.incognitoText.setText(getSwitch(Setting.isIncognito()));
        mBinding.aggregatedSearchText.setText(getSwitch(Setting.isAggregatedSearch()));
        mBinding.homeDisplayNameText.setText(getSwitch(Setting.isHomeDisplayName()));
        mBinding.hotWordText.setText(getSwitch(Setting.isHotWord()));
        mBinding.siteSearchText.setText(getSwitch(Setting.isSiteSearch()));
        mBinding.removeAdText.setText(getSwitch(Setting.isRemoveAd()));
        mBinding.languageText.setText((lang = ResUtil.getStringArray(R.array.select_language))[Setting.getLanguage()]);
        mBinding.configCacheText.setText((configCache = ResUtil.getStringArray(R.array.select_config_cache))[Setting.getConfigCache()]);
    }

    @Override
    protected void initEvent() {
        mBinding.size.setOnClickListener(this::setSize);
        mBinding.background.setOnClickListener(this::setBackground);
        mBinding.coverBackground.setOnClickListener(view -> showColorDialog(true));
        mBinding.speed.setOnClickListener(this::setSpeed);
        mBinding.speed.setOnLongClickListener(this::resetSpeed);
        mBinding.incognito.setOnClickListener(this::setIncognito);
        mBinding.aggregatedSearch.setOnClickListener(this::setAggregatedSearch);
        mBinding.homeDisplayName.setOnClickListener(this::setHomeDisplayName);
        mBinding.hotWord.setOnClickListener(this::setHotWord);
        mBinding.siteSearch.setOnClickListener(this::setSiteSearch);
        mBinding.removeAd.setOnClickListener(this::setRemoveAd);
        mBinding.language.setOnClickListener(this::setLanguage);
        mBinding.configCache.setOnClickListener(this::setConfigCache);
        mBinding.reset.setOnClickListener(this::onReset);
    }

    private void setSize(View view) {
        new MaterialAlertDialogBuilder(getActivity()).setTitle(R.string.setting_size).setNegativeButton(R.string.dialog_negative, null).setSingleChoiceItems(size, Setting.getSize(), (dialog, which) -> {
            mBinding.sizeText.setText(size[which]);
            Setting.putSize(which);
            RefreshEvent.size();
            dialog.dismiss();
        }).show();
    }


    private String getBackgroundText() {
        background = ResUtil.getStringArray(R.array.select_background);
        int mode = Math.max(0, Math.min(Setting.getWallMode(), background.length - 1));
        return mode == 2 ? background[mode] + " " + String.format(Locale.getDefault(), "#%06X", Setting.getWallColor() & 0xFFFFFF) : background[mode];
    }

    private void setBackground(View view) {
        new MaterialAlertDialogBuilder(getActivity()).setTitle(R.string.setting_background).setNegativeButton(R.string.dialog_negative, null).setSingleChoiceItems(background, Setting.getWallMode(), (dialog, which) -> {
            dialog.dismiss();
            if (which == 0) {
                Setting.putWallMode(0);
                mBinding.backgroundText.setText(getBackgroundText());
                RefreshEvent.wall();
            } else if (which == 1) {
                showWallpaperDialog();
            } else {
                showColorDialog(false);
            }
        }).show();
    }

    private void showWallpaperDialog() {
        EditText input = new EditText(getActivity());
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint(R.string.setting_background_url_hint);
        input.setText(Setting.getWallUrl());
        input.setSelection(input.getText().length());
        int padding = ResUtil.dp2px(24);
        LinearLayout layout = new LinearLayout(getActivity());
        layout.setPadding(padding, padding / 2, padding, 0);
        layout.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(getActivity()).setTitle(R.string.setting_background_url).setView(layout).setNegativeButton(R.string.dialog_negative, null).setPositiveButton(R.string.dialog_positive, (dialog, which) -> loadWallpaper(input.getText().toString().trim())).show();
    }

    private void loadWallpaper(String url) {
        if (TextUtils.isEmpty(url) || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Notify.show(R.string.setting_background_error);
            return;
        }
        Notify.progress(getActivity());
        App.execute(() -> {
            try {
                Bitmap bitmap = Glide.with(App.get()).asBitmap().load(url).centerCrop().override(ResUtil.getScreenWidth(), ResUtil.getScreenHeight()).skipMemoryCache(true).diskCacheStrategy(DiskCacheStrategy.NONE).submit().get();
                File temp = FileUtil.getWall(5);
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, output)) throw new IllegalStateException("compress");
                }
                bitmap.recycle();
                File target = FileUtil.getWall(0);
                if (target.exists()) target.delete();
                if (!temp.renameTo(target)) throw new IllegalStateException("rename");
                Setting.putWallUrl(url);
                Setting.putWall(0);
                Setting.putWallMode(1);
                App.post(() -> {
                    Notify.dismiss();
                    mBinding.backgroundText.setText(getBackgroundText());
                    RefreshEvent.wall();
                });
            } catch (Exception e) {
                App.post(() -> {
                    Notify.dismiss();
                    Notify.show(R.string.setting_background_error);
                });
            }
        });
    }

    private String getCoverBackgroundText() {
        int color = Setting.getCoverColor();
        return color == 0 ? background[0] : String.format(Locale.getDefault(), "#%06X", color & 0xFFFFFF);
    }

    private void showColorDialog(boolean cover) {
        int padding = ResUtil.dp2px(24);
        LinearLayout layout = new LinearLayout(getActivity());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padding, padding / 2, padding, 0);
        ColorPaletteView palette = new ColorPaletteView(getActivity());
        palette.setColor(cover && Setting.getCoverColor() == 0 ? 0xFF202020 : cover ? Setting.getCoverColor() : Setting.getWallColor());
        layout.addView(palette, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ResUtil.dp2px(260)));
        TextView brightness = new TextView(getActivity());
        brightness.setText(R.string.setting_background_brightness);
        layout.addView(brightness);
        SeekBar seekBar = new SeekBar(getActivity());
        seekBar.setMax(100);
        seekBar.setProgress(Math.round(palette.getValue() * 100));
        layout.addView(seekBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View preview = new View(getActivity());
        preview.setBackgroundColor(palette.getColor());
        layout.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ResUtil.dp2px(40)));
        TextView hex = new TextView(getActivity());
        hex.setGravity(android.view.Gravity.CENTER);
        hex.setText(String.format(Locale.getDefault(), "#%06X", palette.getColor() & 0xFFFFFF));
        layout.addView(hex);
        Runnable update = () -> {
            preview.setBackgroundColor(palette.getColor());
            hex.setText(String.format(Locale.getDefault(), "#%06X", palette.getColor() & 0xFFFFFF));
        };
        palette.setOnColorChangeListener(update);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                palette.setValue(progress / 100f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        new MaterialAlertDialogBuilder(getActivity()).setTitle(cover ? R.string.setting_cover_background : R.string.setting_background_color).setView(layout).setNegativeButton(R.string.dialog_negative, null).setPositiveButton(R.string.dialog_positive, (dialog, which) -> {
            if (cover) {
                Setting.putCoverColor(palette.getColor());
                mBinding.coverBackgroundText.setText(getCoverBackgroundText());
                RefreshEvent.config();
            } else {
                Setting.putWallColor(palette.getColor());
                Setting.putWallMode(2);
                mBinding.backgroundText.setText(getBackgroundText());
                RefreshEvent.wall();
            }
        }).show();
    }

    private String getSpeedText() {
        return String.format(Locale.getDefault(), "%.2f", Setting.getPlaySpeed());
    }

    private void setSpeed(View view) {
        float speed = Setting.getPlaySpeed();
        float addon = speed >= 2 ? 1.0f : 0.1f;
        speed = speed >= 5 ? 0.2f : Math.min(speed + addon, 5.0f);
        Setting.putPlaySpeed(speed);
        mBinding.backgroundText.setText(getBackgroundText());
        mBinding.speedText.setText(getSpeedText());
    }

    private boolean resetSpeed(View view) {
        Setting.putPlaySpeed(1.0f);
        mBinding.backgroundText.setText(getBackgroundText());
        mBinding.speedText.setText(getSpeedText());
        return true;
    }

    private void setIncognito(View view) {
        Setting.putIncognito(!Setting.isIncognito());
        mBinding.incognitoText.setText(getSwitch(Setting.isIncognito()));
    }

    private void setAggregatedSearch(View view) {
        Setting.putAggregatedSearch(!Setting.isAggregatedSearch());
        mBinding.aggregatedSearchText.setText(getSwitch(Setting.isAggregatedSearch()));
    }

    private void setHomeDisplayName(View view) {
        Setting.putHomeDisplayName(!Setting.isHomeDisplayName());
        mBinding.homeDisplayNameText.setText(getSwitch(Setting.isHomeDisplayName()));
        RefreshEvent.config();
    }

    private void setHotWord(View view) {
        Setting.putHotWord(!Setting.isHotWord());
        mBinding.hotWordText.setText(getSwitch(Setting.isHotWord()));
        RefreshEvent.config();
    }

    private void setSiteSearch(View view) {
        Setting.putSiteSearch(!Setting.isSiteSearch());
        mBinding.siteSearchText.setText(getSwitch(Setting.isSiteSearch()));
    }

    private void setRemoveAd(View view) {
        Setting.putRemoveAd(!Setting.isRemoveAd());
        mBinding.removeAdText.setText(getSwitch(Setting.isRemoveAd()));
    }

    private void setLanguage(View view) {
        new MaterialAlertDialogBuilder(getActivity()).setTitle(R.string.setting_language).setNegativeButton(R.string.dialog_negative, null).setSingleChoiceItems(lang, Setting.getLanguage(), (dialog, which) -> {
            mBinding.languageText.setText(lang[which]);
            Setting.putLanguage(which);
            LanguageUtil.setLocale(LanguageUtil.getLocale(Setting.getLanguage()));
            dialog.dismiss();
            App.post(() -> Util.restartApp(getActivity()), 1000);
        }).show();
    }

    private void setConfigCache(View view) {
        int index = Setting.getConfigCache();
        Setting.putConfigCache(index = index == configCache.length - 1 ? 0 : ++index);
        mBinding.configCacheText.setText(configCache[index]);
    }

    private void onReset(View view) {
        new MaterialAlertDialogBuilder(getActivity()).setTitle(R.string.dialog_reset_app).setMessage(R.string.dialog_reset_app_data).setNegativeButton(R.string.dialog_negative, null).setPositiveButton(R.string.dialog_positive, (dialog, which) -> reset()).show();
    }

    private void reset() {
        new Thread(() -> {
            Shell.exec("pm clear " + App.get().getPackageName());
        }).start();
    }

}
