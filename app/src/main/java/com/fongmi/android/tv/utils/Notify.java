package com.fongmi.android.tv.utils;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationManagerCompat;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ViewProgressBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class Notify {

    public static final String DEFAULT = "default";
    public static final int ID = 9527;
    private AlertDialog mDialog;
    private AlertDialog mErrorDialog;
    private String mErrorMessage;
    private Toast mToast;

    private static class Loader {
        static volatile Notify INSTANCE = new Notify();
    }

    private static Notify get() {
        return Loader.INSTANCE;
    }

    public static void createChannel() {
        NotificationManagerCompat notifyMgr = NotificationManagerCompat.from(App.get());
        notifyMgr.createNotificationChannel(new NotificationChannelCompat.Builder(DEFAULT, NotificationManagerCompat.IMPORTANCE_LOW).setName("TV").build());
    }

    public static String getError(int resId, Throwable e) {
        if (TextUtils.isEmpty(e.getMessage())) return ResUtil.getString(resId);
        return ResUtil.getString(resId) + "\n" + e.getMessage();
    }

    public static void show(Notification notification) {
        if (ActivityCompat.checkSelfPermission(App.get(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManagerCompat.from(App.get()).notify(ID, notification);
    }

    public static void show(int resId) {
        if (resId != 0) show(ResUtil.getString(resId));
    }

    public static void show(String text) {
        get().makeText(text);
    }

    public static void showError(Throwable e) {
        showError(format(e));
    }

    public static void showError(String message) {
        if (!TextUtils.isEmpty(message)) App.post(() -> get().createError(message));
    }

    private static String format(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null && (cause instanceof java.util.concurrent.ExecutionException || cause instanceof java.lang.reflect.InvocationTargetException)) cause = cause.getCause();
        String message = cause.getMessage();
        String text = TextUtils.isEmpty(message) ? cause.getClass().getSimpleName() : message.trim();
        if (!text.contains(cause.getClass().getSimpleName())) text = cause.getClass().getSimpleName() + ": " + text;
        return text.length() > 6000 ? text.substring(0, 6000) + "\n..." : text;
    }

    private void createError(String message) {
        Activity activity = App.activity();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            makeText(message);
            return;
        }
        if (mErrorDialog != null && mErrorDialog.isShowing() && message.equals(mErrorMessage)) return;
        dismissError();
        mErrorMessage = message;
        mErrorDialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.error_title)
                .setMessage(message)
                .setPositiveButton(R.string.dialog_positive, null)
                .setNeutralButton(R.string.error_copy, (dialog, which) -> copy(message))
                .create();
        mErrorDialog.setOnDismissListener(dialog -> {
            mErrorDialog = null;
            mErrorMessage = null;
        });
        mErrorDialog.show();
    }

    private void dismissError() {
        try {
            if (mErrorDialog != null) mErrorDialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    private void copy(String message) {
        ClipboardManager clipboard = (ClipboardManager) App.get().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("error", message));
    }

    public static void progress(Context context) {
        dismiss();
        get().create(context);
    }

    public static void dismiss() {
        try {
            if (get().mDialog != null) get().mDialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    private void create(Context context) {
        ViewProgressBinding binding = ViewProgressBinding.inflate(LayoutInflater.from(context));
        mDialog = new MaterialAlertDialogBuilder(context).setView(binding.getRoot()).create();
        mDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        mDialog.show();
    }

    private void makeText(String message) {
        if (mToast != null) mToast.cancel();
        if (TextUtils.isEmpty(message)) return;
        mToast = Toast.makeText(App.get(), message, Toast.LENGTH_LONG);
        mToast.show();
    }
}
