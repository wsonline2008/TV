package com.fongmi.android.tv.player.exo;

import androidx.annotation.NonNull;

import com.fongmi.android.tv.Setting;
import com.fongmi.android.tv.player.AdSegmentFilter;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Intercepts HLS playlist responses and strips embedded ad segments
 * (segments whose path does not contain the main video id taken from
 * the playlist url's parent directory). Controlled by the
 * "skip ad segments" setting, on by default.
 */
public class AdFilterInterceptor implements Interceptor {

    private volatile String currentId;

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Response response = chain.proceed(chain.request());
        if (!Setting.isRemoveAd()) return response;
        String url = response.request().url().toString();
        String path = response.request().url().encodedPath().toLowerCase();
        if (!path.endsWith(".m3u8")) return response;
        ResponseBody body = response.body();
        if (body == null) return response;
        String content = body.string();
        String filtered = process(url, content);
        MediaType type = body.contentType();
        return response.newBuilder()
                .removeHeader("Content-Length")
                .body(ResponseBody.create(filtered, type))
                .build();
    }

    private String process(String url, String content) {
        String parent = AdSegmentFilter.extractId(url);
        if (parent != null && content.contains("/" + parent + "/")) {
            // Direct media playlist, or master playlist whose variant
            // uris carry the id: remember it for the variant request,
            // whose own parent directory is generic (e.g. hls).
            currentId = parent;
            return AdSegmentFilter.filter(content, parent);
        }
        String id = currentId;
        if (id != null && content.contains("/" + id + "/")) {
            return AdSegmentFilter.filter(content, id);
        }
        return content;
    }
}
