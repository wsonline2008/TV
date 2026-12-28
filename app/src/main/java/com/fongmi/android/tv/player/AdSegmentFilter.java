package com.fongmi.android.tv.player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Removes embedded ad segments from an HLS media playlist.
 * The main video id is the parent directory name of the playlist url,
 * e.g. https://host/20261227/0upn2xuS/index.m3u8 -> 0upn2xuS.
 * Segments whose uri does not contain /id/ are treated as ads.
 */
public class AdSegmentFilter {

    private static final Set<String> GENERIC = new HashSet<>();

    static {
        GENERIC.add("hls");
        GENERIC.add("index");
        GENERIC.add("playlist");
        GENERIC.add("stream");
        GENERIC.add("video");
        GENERIC.add("vod");
        GENERIC.add("live");
        GENERIC.add("media");
        GENERIC.add("ts");
        GENERIC.add("m3u8");
        GENERIC.add("dash");
        GENERIC.add("output");
    }

    /** Extract the main video id from a playlist url (parent directory name), or null. */
    public static String extractId(String url) {
        if (url == null) return null;
        String path = url;
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        int scheme = path.indexOf("://");
        if (scheme >= 0) {
            int slash = path.indexOf('/', scheme + 3);
            if (slash < 0) return null;
            path = path.substring(slash);
        }
        String[] parts = path.split("/");
        // parts: ["", "20261227", "0upn2xuS", "index.m3u8"]
        if (parts.length < 3) return null;
        String parent = parts[parts.length - 2];
        return isIdLike(parent) ? parent : null;
    }

    static boolean isIdLike(String name) {
        if (name == null || name.length() < 6 || name.length() > 32) return false;
        if (GENERIC.contains(name.toLowerCase())) return false;
        if (name.matches("\\d+(kb|k|mb|m|p)")) return false;
        boolean hasLetter = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetter(c)) hasLetter = true;
            else if (!Character.isDigit(c) && c != '-' && c != '_') return false;
        }
        return hasLetter;
    }

    static boolean containsId(String uri, String id) {
        return uri.contains("/" + id + "/") || uri.startsWith(id + "/");
    }

    /**
     * Filter ad segments out of a media playlist.
     * Returns the original content when nothing was removed or when
     * filtering would remove every segment (safety guard).
     */
    public static String filter(String content, String id) {
        if (content == null || id == null || !content.contains("#EXTINF")) return content;
        String[] lines = content.split("\n", -1);
        List<String> out = new ArrayList<>(lines.length);
        int kept = 0;
        int removed = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.startsWith("#EXTINF") && i + 1 < lines.length) {
                String next = lines[i + 1].trim();
                if (!next.isEmpty() && !next.startsWith("#")) {
                    if (containsId(next, id)) {
                        kept++;
                        out.add(lines[i]);
                        out.add(lines[i + 1]);
                    } else {
                        removed++;
                    }
                    i++;
                    continue;
                }
            }
            out.add(lines[i]);
        }
        if (removed == 0 || kept == 0) return content;
        return String.join("\n", out);
    }
}
