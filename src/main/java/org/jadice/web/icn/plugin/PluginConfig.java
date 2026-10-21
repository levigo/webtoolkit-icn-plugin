package org.jadice.web.icn.plugin;

import java.util.Map;

/**
 * The plugin configuration as saved by the admin panel ({@code JwtPluginDojo.ConfigurationPane}), with the
 * validation both sides agree on. Two modes:
 * <ul>
 * <li><b>P8 annotations enabled</b>: P8 documents are opened with a signed token ({@code icn://}), which needs
 * the token secret; nothing is transferred.</li>
 * <li><b>P8 annotations disabled</b>: every document is downloaded from Content Navigator (needs its server URL)
 * and uploaded to the viewer ({@code upload://}); no annotations.</li>
 * </ul>
 * The viewer URL is always required and must be an absolute {@code http://} or {@code https://} URL. Content
 * Navigator's Content Security Policy ({@code frame-src 'self' https:}) allows the viewer in the plugin's iframe
 * only over HTTPS or on the same origin as Content Navigator, so an {@code http://} URL only works for a viewer
 * deployed on the Content Navigator origin (same scheme, host and port).
 */
final class PluginConfig {

    /** Default lifetime of a token (first open) when the admin panel leaves the field empty. */
    static final long DEFAULT_TOKEN_TTL_MINUTES = 480L;
    static final int MIN_SECRET_LENGTH = 32;

    /** Viewer theme for Content Navigator 3.x (Carbon look); the default. */
    static final String THEME_MODERN = "icn";
    /** Viewer theme for the older Content Navigator look, with a compact toolbar. */
    static final String THEME_CLASSIC = "icn-classic";

    private final String viewerUrl;
    private final String icnServerUrl;
    private final boolean p8AnnotationsEnabled;
    private final String tokenSecret;
    private final long tokenTtlMinutes;
    private final String theme;

    private PluginConfig(String viewerUrl, String icnServerUrl, boolean p8AnnotationsEnabled, String tokenSecret,
                         long tokenTtlMinutes, String theme) {
        this.viewerUrl = viewerUrl;
        this.icnServerUrl = icnServerUrl;
        this.p8AnnotationsEnabled = p8AnnotationsEnabled;
        this.tokenSecret = tokenSecret;
        this.tokenTtlMinutes = tokenTtlMinutes;
        this.theme = theme;
    }

    /**
     * @param json the parsed configuration ({@code com.ibm.json.java.JSONObject} is a {@code Map})
     */
    static PluginConfig of(Map<?, ?> json) {
        return new PluginConfig(trimmed(json.get("viewerUrl")), trimmed(json.get("icnServerURI")),
                Boolean.TRUE.equals(json.get("p8AnnotationsEnabled")), trimmed(json.get("tokenSecret")),
                parseTtl(json.get("tokenTtlMinutes")), parseTheme(json.get("theme")));
    }

    /** @return {@code null} when the configuration is usable, otherwise the message to show */
    String validate() {
        if (viewerUrl == null) {
            return "jadice web viewer URL not configured";
        }
        String lower = viewerUrl.toLowerCase();
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            return "jadice web viewer URL must start with http:// or https://";
        }
        if (p8AnnotationsEnabled) {
            if (tokenSecret == null || tokenSecret.length() < MIN_SECRET_LENGTH) {
                return "Token secret (at least " + MIN_SECRET_LENGTH + " characters) is required when P8 annotations "
                        + "are enabled";
            }
        } else if (icnServerUrl == null) {
            return "Content Navigator server URL is required when P8 annotations are disabled";
        }
        return null;
    }

    /**
     * @param serverType ICN's {@code serverType} request parameter ({@code p8}, {@code cm}, ...)
     * @return whether the document is opened with a signed token: P8 annotations enabled and a P8 repository
     */
    boolean usesToken(String serverType) {
        return p8AnnotationsEnabled && "p8".equalsIgnoreCase(serverType);
    }

    String getViewerUrl() {
        return viewerUrl;
    }

    /** @return the Content Navigator base URL for the document download, {@code null} when not configured */
    String getIcnServerUrl() {
        return icnServerUrl;
    }

    boolean isP8AnnotationsEnabled() {
        return p8AnnotationsEnabled;
    }

    String getTokenSecret() {
        return tokenSecret;
    }

    long getTokenTtlMinutes() {
        return tokenTtlMinutes;
    }

    /**
     * @return the value of the viewer's {@code theme} URL parameter: {@link #THEME_MODERN} or
     *         {@link #THEME_CLASSIC}, never anything else
     */
    String getTheme() {
        return theme;
    }

    private static String trimmed(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    /**
     * Only the two known themes are accepted, because the value goes into the viewer URL; a missing or unknown
     * value (configurations saved before the setting existed) means the modern theme.
     */
    private static String parseTheme(Object configured) {
        return THEME_CLASSIC.equals(trimmed(configured)) ? THEME_CLASSIC : THEME_MODERN;
    }

    private static long parseTtl(Object configured) {
        if (configured == null) {
            return DEFAULT_TOKEN_TTL_MINUTES;
        }
        try {
            long ttl = Long.parseLong(String.valueOf(configured).trim());
            return ttl > 0 ? ttl : DEFAULT_TOKEN_TTL_MINUTES;
        } catch (NumberFormatException e) {
            return DEFAULT_TOKEN_TTL_MINUTES;
        }
    }
}
