package com.fongmi.android.tv.utils;

import android.view.View;
import android.widget.TextView;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Vod;
import com.fongmi.android.tv.player.SegmentUtil;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 列表图片上方左右标签：左时长（探测 m3u8），右分类（vod_class/class_name）。
 * 时长仅探测 vod_id 本身就是 m3u8 播放地址的站（如香奶儿/精东），其余不显示。
 */
public class VodOverlay {

    // url -> 格式化时长；空字符串为负缓存（探测失败不再重试）
    private static final ConcurrentHashMap<String, String> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);

    public static void bind(TextView duration, TextView className, Vod item) {
        String clazz = item.getClassName();
        className.setText(clazz);
        className.setVisibility(clazz.isEmpty() ? View.GONE : View.VISIBLE);
        bindDuration(duration, item.getVodId());
    }

    private static void bindDuration(TextView view, String url) {
        view.setTag(url);
        view.setVisibility(View.GONE);
        if (!isM3u8(url)) return;
        String cached = CACHE.get(url);
        if (cached != null) {
            show(view, cached);
            return;
        }
        if (!IN_FLIGHT.add(url)) return;
        POOL.execute(() -> {
            String text = "";
            try {
                long ms = SegmentUtil.fetchDurationMs(url);
                if (ms > 0) text = format(ms);
            } catch (Exception ignored) {
            }
            CACHE.put(url, text);
            IN_FLIGHT.remove(url);
            String result = text;
            App.post(() -> {
                // ViewHolder 可能已复用到其他 item，校验 tag 防错位
                if (url.equals(view.getTag())) show(view, result);
            });
        });
    }

    private static void show(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static boolean isM3u8(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(Locale.ROOT);
        return (lower.startsWith("http://") || lower.startsWith("https://")) && lower.contains(".m3u8");
    }

    private static String format(long ms) {
        long seconds = ms / 1000;
        long h = seconds / 3600;
        long m = seconds % 3600 / 60;
        long s = seconds % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.ROOT, "%d:%02d", m, s);
    }
}
