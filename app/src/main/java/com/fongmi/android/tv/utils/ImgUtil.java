package com.fongmi.android.tv.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.signature.ObjectKey;
import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.Setting;
import com.fongmi.android.tv.api.config.VodConfig;
import com.github.catvod.utils.Json;
import com.google.common.net.HttpHeaders;

import java.util.Map;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import jahirfiquitiva.libs.textdrawable.TextDrawable;

public class ImgUtil {

    // 封面默认 UA：优先设置里的 UA，为空用香奶儿.py 的 iPhone Safari UA（用户实测：之前有 UA 访问不了图片、改用这种 UA 就可以）。不少封面域名拦 okhttp 默认 UA（如 CelebMasta），爬虫不用逐站加 @User-Agent= 后缀，封面也不用下载本地化
    private static final String BROWSER_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 14_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/14.0 Mobile/15E148 Safari/604.1";

    private static String coverUa() {
        String ua = Setting.getUa();
        return TextUtils.isEmpty(ua) ? BROWSER_UA : ua;
    }

    private static ObjectKey getSignature(String url) {
        return new ObjectKey(url + "_" + Setting.getQuality());
    }

    public static void load(String url, CustomTarget<Bitmap> target) {
        if (!TextUtils.isEmpty(url)) Glide.with(App.get()).asBitmap().load(getUrl(url)).skipMemoryCache(true).dontAnimate().signature(getSignature(url)).into(target);
    }

    public static void load(String url, int error, CustomTarget<Drawable> target) {
        if (TextUtils.isEmpty(url)) target.onLoadFailed(ResUtil.getDrawable(error));
        else Glide.with(App.get()).asDrawable().load(getUrl(url)).error(error).skipMemoryCache(true).dontAnimate().signature(getSignature(url)).into(target);
    }

    public static void rect(String text, String url, ImageView view) {
        load(text, url, view, ImageView.ScaleType.CENTER, true);
    }

    public static void oval(String text, String url, ImageView view) {
        load(text, url, view, ImageView.ScaleType.CENTER, false);
    }

    // 封面背景色：ImageView 本身只盖住图片区域，图片比例不满/圆角遮罩外/列表行内图片旁的留白是条目根布局的背景，
    // 只设 ImageView 时留白仍是壁纸/默认色，所以条目根布局也要一起设（未设置颜色时不改根布局原背景）
    public static void applyCoverRoot(View root) {
        int color = Setting.getCoverColor();
        if (root == null || color == 0) return;
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(ResUtil.dp2px(8));
        root.setBackground(drawable);
    }

    public static void load(String text, String url, ImageView view, ImageView.ScaleType scaleType, boolean rect) {
        view.setBackgroundColor(Setting.getCoverColor());
        view.setScaleType(scaleType);
        String decryptMode = decryptMode(url);
        if (decryptMode != null) { loadEncryptedCover(url, view, decryptMode); return; }
        if (!TextUtils.isEmpty(url)) Glide.with(App.get()).asBitmap().load(getUrl(url)).placeholder(R.drawable.ic_img_loading).skipMemoryCache(true).dontAnimate().sizeMultiplier(Setting.getThumbnail()).signature(getSignature(url)).listener(getListener(view, scaleType)).into(view);
        else if (text.length() > 0) view.setImageDrawable(getTextDrawable(text.substring(0, 1), rect));
        else view.setImageResource(R.drawable.ic_img_error);
    }

    public static void loadVod(String text, String url, ImageView view) {
        view.setBackgroundColor(Setting.getCoverColor());
        view.setScaleType(ImageView.ScaleType.CENTER);
        String decryptMode = decryptMode(url);
        if (decryptMode != null) { loadEncryptedCover(url, view, decryptMode); return; }
        if (!TextUtils.isEmpty(url)) Glide.with(App.get()).asBitmap().load(getUrl(url)).placeholder(R.drawable.ic_img_loading).listener(getListener(view)).into(view);
        else if (text.length() > 0) view.setImageDrawable(getTextDrawable(text.substring(0, 1), true));
        else view.setImageResource(R.drawable.ic_img_error);
    }

    public static void loadLive(String url, ImageView view) {
        view.setVisibility(TextUtils.isEmpty(url) ? View.GONE : View.VISIBLE);
        if (TextUtils.isEmpty(url)) view.setImageResource(R.drawable.ic_img_empty);
        else Glide.with(App.get()).asBitmap().load(url).error(R.drawable.ic_img_empty).skipMemoryCache(true).dontAnimate().signature(getSignature(url)).into(view);
    }

    private static Drawable getTextDrawable(String text, boolean rect) {
        TextDrawable.Builder builder = new TextDrawable.Builder().withBorder(ResUtil.dp2px(2), ColorGenerator.get700(text));
        if (rect) return builder.buildRoundRect(text, ColorGenerator.get500(text), ResUtil.dp2px(8));
        return builder.buildRound(text, ColorGenerator.get500(text));
    }

    public static Object getUrl(String url) {
        String param = null;
        url = UrlUtil.convert(url);
        if (url.startsWith("data:")) return url;
        LazyHeaders.Builder builder = new LazyHeaders.Builder();
        if (url.contains("@Headers=")) addHeader(builder, param = url.split("@Headers=")[1].split("@")[0]);
        if (url.contains("@Cookie=")) builder.addHeader(HttpHeaders.COOKIE, param = url.split("@Cookie=")[1].split("@")[0]);
        if (url.contains("@Referer=")) builder.addHeader(HttpHeaders.REFERER, param = url.split("@Referer=")[1].split("@")[0]);
        if (url.contains("@User-Agent=")) builder.addHeader(HttpHeaders.USER_AGENT, param = url.split("@User-Agent=")[1].split("@")[0]);
        else if (!url.toLowerCase().contains("user-agent")) builder.addHeader(HttpHeaders.USER_AGENT, coverUa());
        url = param == null ? url : url.split("@")[0];
        return TextUtils.isEmpty(url) ? null : new GlideUrl(url, builder.build());
    }

    private static void addHeader(LazyHeaders.Builder builder, String header) {
        Map<String, String> map = Json.toMap(Json.parse(header));
        for (Map.Entry<String, String> entry : map.entrySet()) builder.addHeader(UrlUtil.fixHeader(entry.getKey()), entry.getValue());
    }

    private static RequestListener<Bitmap> getListener(ImageView view) {
        return getListener(view, ImageView.ScaleType.CENTER);
    }

    private static RequestListener<Bitmap> getListener(ImageView view, ImageView.ScaleType scaleType) {
        return new RequestListener<>() {
            @Override
            public boolean onLoadFailed(@Nullable GlideException e, Object model, @NonNull Target<Bitmap> target, boolean isFirstResource) {
                view.setImageResource(R.drawable.ic_img_error);
                view.setScaleType(scaleType);
                return true;
            }

            @Override
            public boolean onResourceReady(@NonNull Bitmap resource, @NonNull Object model, Target<Bitmap> target, @NonNull DataSource dataSource, boolean isFirstResource) {
                view.setScaleType(ImageView.ScaleType.CENTER_CROP);
                return false;
            }
        };
    }

    // 加密封面（KISSAV/禁漫/成人短剧等站）：.bnc 为 AES-128-ECB，imkrq/eisees/efzstic 的图片为 AES-128-CBC，密钥均为网页端公开的固定值
    private static final ExecutorService BNC_EXECUTOR = Executors.newFixedThreadPool(4);
    private static final OkHttpClient BNC_CLIENT = new OkHttpClient();
    private static final android.util.LruCache<String, Bitmap> BNC_CACHE = new android.util.LruCache<>(64);
    private static final Map<ImageView, String> BNC_VIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    // 返回解密模式 ecb/cbc，null=不解密。188X 站点 imgDecrypt 开启时不看域名白名单；未开走原白名单兼容旧站
    private static String decryptMode(String url) {
        if (TextUtils.isEmpty(url) || !url.startsWith("http")) return null;
        String siteMode = "";
        try { siteMode = VodConfig.get().getHome().getImgDecrypt(); } catch (Exception ignored) {}
        if (!siteMode.isEmpty()) return siteMode.equals("1") ? (url.contains(".bnc") ? "ecb" : "cbc") : siteMode;
        if (url.contains(".bnc")) return "ecb";
        boolean whitelist = (url.contains("imkrq.com") || url.contains("eisees.com") || url.contains("efzstic.cn"))
                && (url.contains(".jpeg") || url.contains(".webp") || url.contains(".jpg") || url.contains(".png"));
        return whitelist ? "cbc" : null;
    }

    private static Bitmap decryptBitmap(byte[] cipher, String mode) {
        try {
            if (isPlainImage(cipher)) return BitmapFactory.decodeByteArray(cipher, 0, cipher.length);
            byte[] plain;
            if ("ecb".equals(mode)) {
                Cipher aes = Cipher.getInstance("AES/ECB/PKCS5Padding");
                aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec("525202f9149e061d".getBytes("UTF-8"), "AES"));
                plain = aes.doFinal(cipher);
            } else {
                Cipher aes = Cipher.getInstance("AES/CBC/NoPadding");
                aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec("f5d965df75336270".getBytes("UTF-8"), "AES"), new IvParameterSpec("97b60394abc2fbe1".getBytes("UTF-8")));
                plain = aes.doFinal(cipher, 0, cipher.length / 16 * 16);
            }
            return BitmapFactory.decodeByteArray(plain, 0, plain.length);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isPlainImage(byte[] data) {
        return data.length > 4 && ((data[0] == (byte) 0xFF && data[1] == (byte) 0xD8)
                || (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F')
                || (data[0] == (byte) 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G'));
    }

    private static void loadEncryptedCover(String url, ImageView view, String mode) {
        BNC_VIEWS.put(view, url);
        Bitmap cached = BNC_CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            return;
        }
        view.setImageResource(R.drawable.ic_img_loading);
        BNC_EXECUTOR.execute(() -> {
            try (Response response = BNC_CLIENT.newCall(new Request.Builder().url(url).header(HttpHeaders.USER_AGENT, coverUa()).build()).execute()) {
                if (!response.isSuccessful() || response.body() == null) return;
                byte[] cipher = response.body().bytes();
                Bitmap bitmap = decryptBitmap(cipher, mode);
                if (bitmap == null) bitmap = decryptBitmap(cipher, "ecb".equals(mode) ? "cbc" : "ecb");
                if (bitmap == null) return;
                final Bitmap result = bitmap;
                BNC_CACHE.put(url, result);
                view.post(() -> {
                    if (url.equals(BNC_VIEWS.get(view))) {
                        view.setImageBitmap(result);
                        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    }
                });
            } catch (Exception ignored) {
            }
        });
    }
}
