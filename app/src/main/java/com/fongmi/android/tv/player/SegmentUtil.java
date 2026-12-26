package com.fongmi.android.tv.player;

import android.os.Environment;
import android.text.TextUtils;

import com.fongmi.android.tv.App;
import com.github.catvod.net.OkHttp;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SegmentUtil {

    private static final Pattern BANDWIDTH = Pattern.compile("BANDWIDTH=(\\d+)");

    private static String cacheUrl;
    private static long[] cacheEnds;
    private static long cacheSequence;

    public interface Callback {

        void onResult(int segment);

        void onError(String message);
    }

    public static void getSegment(Players players, Callback callback) {
        String url = players == null ? null : players.getUrl();
        Map<String, String> headers = players == null ? null : players.getHeaders();
        long position = players == null ? 0 : players.getPosition();
        if (TextUtils.isEmpty(url)) {
            callback.onError("暂无播放地址");
            return;
        }
        App.execute(() -> {
            try {
                int segment = segmentAt(url, headers, position);
                App.post(() -> callback.onResult(segment));
            } catch (Exception e) {
                String message = TextUtils.isEmpty(e.getMessage()) ? "获取分片失败" : e.getMessage();
                App.post(() -> callback.onError(message));
            }
        });
    }

    // 探测 m3u8 总时长（毫秒），供列表时长标签使用；失败抛异常由调用方处理
    public static long fetchDurationMs(String url) throws Exception {
        Playlist playlist = fetch(url, null);
        return playlist.ends.length == 0 ? 0 : playlist.ends[playlist.ends.length - 1];
    }

    public static synchronized void clearCache() {
        cacheUrl = null;
        cacheEnds = null;
        cacheSequence = 0;
    }

    public static String save(String fileName, String line) throws IOException {
        File download = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        try {
            return write(new File(download, fileName), line);
        } catch (Exception e) {
            File dir = App.get().getExternalFilesDir(null);
            if (dir == null) throw new IOException("无可写目录");
            return write(new File(dir, fileName), line);
        }
    }

    private static String write(File file, String line) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("无法创建目录 " + parent.getAbsolutePath());
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
            writer.write(line);
            writer.write("\n");
        }
        return file.getAbsolutePath();
    }

    private static int segmentAt(String url, Map<String, String> headers, long position) throws Exception {
        long[] ends;
        long sequence;
        synchronized (SegmentUtil.class) {
            if (url.equals(cacheUrl) && cacheEnds != null) {
                ends = cacheEnds;
                sequence = cacheSequence;
            } else {
                Playlist playlist = fetch(url, headers);
                ends = playlist.ends;
                sequence = playlist.sequence;
                cacheUrl = url;
                cacheEnds = ends;
                cacheSequence = sequence;
            }
        }
        int index = ends.length - 1;
        int low = 0;
        int high = ends.length - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            if (position < ends[mid]) {
                index = mid;
                high = mid - 1;
            } else {
                low = mid + 1;
            }
        }
        return (int) (sequence + index + 1);
    }

    private static Playlist fetch(String url, Map<String, String> headers) throws Exception {
        String current = url;
        for (int i = 0; i < 3; i++) {
            // Headers.of(null) 会抛 NPE 被 OkHttp.string 吞掉返回空串，时长探测传 null 时必须走无 headers 重载
            String text = headers == null ? OkHttp.string(current) : OkHttp.string(current, headers);
            if (TextUtils.isEmpty(text)) throw new Exception("拉取 m3u8 失败");
            if (!text.contains("#EXTM3U")) throw new Exception("不是 m3u8");
            if (text.contains("#EXT-X-STREAM-INF")) {
                String variant = bestVariant(current, text);
                if (TextUtils.isEmpty(variant)) throw new Exception("不是 m3u8");
                current = variant;
                continue;
            }
            return parse(text);
        }
        throw new Exception("不是 m3u8");
    }

    private static String bestVariant(String base, String text) throws Exception {
        String best = null;
        long bestBandwidth = -1;
        long bandwidth = -1;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                Matcher matcher = BANDWIDTH.matcher(line);
                bandwidth = matcher.find() ? Long.parseLong(matcher.group(1)) : 0;
            } else if (!line.isEmpty() && !line.startsWith("#")) {
                if (bandwidth > bestBandwidth) {
                    bestBandwidth = bandwidth;
                    best = new URL(new URL(base), line).toString();
                }
                bandwidth = -1;
            }
        }
        return best;
    }

    private static Playlist parse(String text) throws Exception {
        long sequence = 0;
        long total = 0;
        List<Long> ends = new ArrayList<>();
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                try {
                    sequence = Long.parseLong(line.substring(line.indexOf(':') + 1).trim());
                } catch (NumberFormatException ignored) {
                }
            } else if (line.startsWith("#EXTINF:")) {
                String value = line.substring("#EXTINF:".length());
                int comma = value.indexOf(',');
                if (comma >= 0) value = value.substring(0, comma);
                try {
                    total += Math.round(Double.parseDouble(value.trim()) * 1000);
                    ends.add(total);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (ends.isEmpty()) throw new Exception("不是 m3u8");
        long[] result = new long[ends.size()];
        for (int i = 0; i < ends.size(); i++) result[i] = ends.get(i);
        return new Playlist(result, sequence);
    }

    private static class Playlist {

        private final long[] ends;
        private final long sequence;

        private Playlist(long[] ends, long sequence) {
            this.ends = ends;
            this.sequence = sequence;
        }
    }
}
