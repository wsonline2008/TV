package com.fongmi.android.tv.utils;

import android.os.Environment;
import android.util.Log;

import com.fongmi.android.tv.App;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Error-level file log for on-device troubleshooting (TV boxes have no easy adb).
 * Writes to Download/okvod.log, falling back to the app external files dir.
 * Rotates at 2MB (okvod.log -> okvod.log.1). Only errors are written.
 */
public class FileLog {

    private static final String TAG = "FileLog";
    private static final String FILE_NAME = "okvod.log";
    private static final long MAX_BYTES = 2L * 1024 * 1024;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile File logFile;
    private static volatile boolean crashHandlerInstalled;

    public static void error(String tag, String message) {
        error(tag, message, null);
    }

    public static void error(String tag, String message, Throwable throwable) {
        Log.e(tag, message, throwable);
        String line = format(tag, message, throwable);
        try {
            EXECUTOR.execute(() -> write(line));
        } catch (Throwable ignored) {
        }
    }

    /** Log uncaught exceptions to file, then delegate to the previous handler (crash page). */
    public static void installCrashHandler() {
        if (crashHandlerInstalled) return;
        crashHandlerInstalled = true;
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                write(format("Crash", "Uncaught exception on thread " + thread.getName(), throwable));
            } catch (Throwable ignored) {
            }
            if (previous != null) previous.uncaughtException(thread, throwable);
        });
    }

    private static String format(String tag, String message, Throwable throwable) {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
        StringBuilder builder = new StringBuilder();
        builder.append(time).append(" E/").append(tag).append(": ").append(message).append('\n');
        if (throwable != null) {
            StringWriter writer = new StringWriter();
            throwable.printStackTrace(new PrintWriter(writer));
            builder.append(writer).append('\n');
        }
        return builder.toString();
    }

    private static synchronized void write(String line) {
        File file = resolve();
        if (file == null) return;
        try {
            rotate(file);
            try (FileWriter writer = new FileWriter(file, true)) {
                writer.write(line);
            }
        } catch (Throwable e) {
            // Download dir not writable (permission/scoped storage): fall back once.
            File fallback = fallbackFile();
            if (fallback != null && !fallback.equals(file)) {
                logFile = fallback;
                try {
                    rotate(fallback);
                    try (FileWriter writer = new FileWriter(fallback, true)) {
                        writer.write(line);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static File resolve() {
        if (logFile != null) return logFile;
        try {
            File download = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (download != null && (download.exists() || download.mkdirs())) {
                logFile = new File(download, FILE_NAME);
                return logFile;
            }
        } catch (Throwable ignored) {
        }
        logFile = fallbackFile();
        return logFile;
    }

    private static File fallbackFile() {
        try {
            File dir = App.get().getExternalFilesDir(null);
            if (dir != null) return new File(dir, FILE_NAME);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void rotate(File file) {
        try {
            if (file.exists() && file.length() > MAX_BYTES) {
                File old = new File(file.getParentFile(), FILE_NAME + ".1");
                if (old.exists()) old.delete();
                file.renameTo(old);
            }
        } catch (Throwable ignored) {
        }
    }
}
