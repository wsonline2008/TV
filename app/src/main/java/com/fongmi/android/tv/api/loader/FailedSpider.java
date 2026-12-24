package com.fongmi.android.tv.api.loader;

import com.fongmi.android.tv.exception.SpiderLoadException;
import com.fongmi.android.tv.utils.FileLog;
import com.github.catvod.crawler.Spider;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Placeholder returned when a spider fails to load. Content calls rethrow the
 * load failure so SiteViewModel shows it via Notify.showError instead of the
 * site silently appearing empty. Aggregate search already catches Throwable
 * per site, so it stays quiet there. Sniffing helpers keep safe defaults.
 */
public class FailedSpider extends Spider {

    private final SpiderLoadException error;

    public FailedSpider(String kind, String key, String api, Throwable cause) {
        String reason = cause == null ? "" : ": " + cause;
        this.error = new SpiderLoadException(kind + "爬虫加载失败（" + key + "，" + api + "）" + reason, cause);
        FileLog.error("SpiderLoad", error.getMessage(), cause);
    }

    private SpiderLoadException fail() {
        return error;
    }

    @Override
    public String homeContent(boolean filter) {
        throw fail();
    }

    @Override
    public String homeVideoContent() {
        throw fail();
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) {
        throw fail();
    }

    @Override
    public String detailContent(List<String> ids) {
        throw fail();
    }

    @Override
    public String searchContent(String key, boolean quick) {
        throw fail();
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) {
        throw fail();
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) {
        throw fail();
    }

    @Override
    public String liveContent() {
        throw fail();
    }

    @Override
    public String action(String action) {
        throw fail();
    }

    @Override
    public boolean manualVideoCheck() {
        return false;
    }

    @Override
    public boolean isVideoFormat(String url) {
        return false;
    }

    @Override
    public Object[] proxyLocal(Map<String, String> params) {
        return null;
    }
}
