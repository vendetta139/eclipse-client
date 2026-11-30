package ru.eclipse.client.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import ru.example.donorprefix.visual.VisualConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Асинхронная проверка обновлений ECLIPSE CLIENT через GitHub Raw JSON.
 */
public final class UpdateChecker {

    public static final String UPDATE_JSON_URL = "https://raw.githubusercontent.com/vendetta139/eclipse-client/main/version.json";

    private static final long PERIODIC_CHECK_MINUTES = 3L;

    private static final AtomicBoolean CHECK_IN_FLIGHT = new AtomicBoolean(false);
    private static final AtomicBoolean SCHEDULER_STARTED = new AtomicBoolean(false);
    private static final ExecutorService HTTP_EXECUTOR = new ThreadPoolExecutor(
            0, 2, 15L, TimeUnit.SECONDS, new SynchronousQueue<>(),
            r -> {
                Thread t = new Thread(r, "Eclipse-UpdateHttp");
                t.setDaemon(true);
                return t;
            }
    );
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .executor(HTTP_EXECUTOR)
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Eclipse-UpdateChecker");
        t.setDaemon(true);
        return t;
    });

    private static volatile UpdateInfo pendingUpdate = null;
    private static volatile String lastLoggedVersion = null;

    public record UpdateInfo(String currentVersion, String latestVersion, String downloadUrl, List<String> changelog) {}

    private UpdateChecker() {}

    public static String getCurrentModVersion() {
        return FabricLoader.getInstance()
                .getModContainer(EclipseClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("2.0.0");
    }

    public static UpdateInfo getPendingUpdate() {
        VisualConfig cfg = VisualConfig.getInstance();
        if (cfg != null && !cfg.checkUpdates) {
            return null;
        }
        return pendingUpdate;
    }

    public static void checkAsync() {
        startPeriodicChecksIfNeeded();

        VisualConfig cfg = VisualConfig.getInstance();
        if (cfg != null && !cfg.checkUpdates) {
            return;
        }
        if (!CHECK_IN_FLIGHT.compareAndSet(false, true)) {
            return;
        }

        String currentVersion = getCurrentModVersion();

        // Опциональный тестовый режим через -Declipse.updateTestFile=path/to/version.json
        String testFileProp = System.getProperty("eclipse.updateTestFile");
        if (testFileProp != null && !testFileProp.isBlank()) {
            CompletableFuture.runAsync(() -> {
                try {
                    String json = Files.readString(Path.of(testFileProp), StandardCharsets.UTF_8);
                    handleManifestResponse(json, currentVersion);
                } catch (Throwable ignored) {
                } finally {
                    CHECK_IN_FLIGHT.set(false);
                }
            });
            return;
        }

        try {
            URI uri = URI.create(UPDATE_JSON_URL);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "EclipseClient/" + currentVersion)
                    .GET()
                    .build();

            HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .whenComplete((response, ex) -> {
                        try {
                            if (ex == null && response != null && response.statusCode() == 200 && response.body() != null) {
                                handleManifestResponse(response.body(), currentVersion);
                            }
                        } finally {
                            CHECK_IN_FLIGHT.set(false);
                        }
                    });
        } catch (Throwable ignored) {
            CHECK_IN_FLIGHT.set(false);
        }
    }

    private static void startPeriodicChecksIfNeeded() {
        if (SCHEDULER_STARTED.compareAndSet(false, true)) {
            SCHEDULER.scheduleAtFixedRate(
                    UpdateChecker::checkAsync,
                    PERIODIC_CHECK_MINUTES,
                    PERIODIC_CHECK_MINUTES,
                    TimeUnit.MINUTES
            );
        }
    }

    private static void handleManifestResponse(String body, String currentVersion) {
        UpdateInfo info = parseManifestIfNewer(body, currentVersion);
        pendingUpdate = info;
        if (info != null && !info.latestVersion().equals(lastLoggedVersion)) {
            lastLoggedVersion = info.latestVersion();
            EclipseClient.LOGGER.info("Доступно обновление ECLIPSE CLIENT: v{} -> v{}",
                    info.currentVersion(), info.latestVersion());
        }
    }

    public static UpdateInfo parseManifestIfNewer(String jsonBody, String currentVersion) {
        if (jsonBody == null || jsonBody.isBlank()) return null;
        try {
            JsonElement parsed = JsonParser.parseString(jsonBody);
            if (parsed == null || !parsed.isJsonObject()) return null;
            JsonObject root = parsed.getAsJsonObject();

            String rootUrl = getStringOrEmpty(root, "download_url");
            List<String> rootChanges = readChangelog(root);

            return extractCandidate(root, currentVersion, rootUrl, rootChanges);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static UpdateInfo extractCandidate(JsonObject obj, String currentVersion, String fallbackUrl, List<String> fallbackChanges) {
        if (obj == null || !obj.has("version") || !obj.get("version").isJsonPrimitive()) {
            return null;
        }
        String remoteVersion = obj.get("version").getAsString().trim();
        if (remoteVersion.isEmpty() || !isNewerVersion(currentVersion, remoteVersion)) {
            return null;
        }
        String url = getStringOrEmpty(obj, "download_url");
        if (url.isEmpty()) {
            url = fallbackUrl;
        }
        List<String> changes = readChangelog(obj);
        if (changes.isEmpty() && fallbackChanges != null) {
            changes = fallbackChanges;
        }
        return new UpdateInfo(stripPrefix(currentVersion), stripPrefix(remoteVersion), url, changes);
    }

    private static String getStringOrEmpty(JsonObject obj, String key) {
        return obj.has(key) && obj.get(key).isJsonPrimitive()
                ? obj.get(key).getAsString().trim()
                : "";
    }

    private static List<String> readChangelog(JsonObject obj) {
        List<String> changes = new ArrayList<>();
        if (obj.has("changelog") && obj.get("changelog").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("changelog");
            for (JsonElement el : arr) {
                if (el != null && el.isJsonPrimitive()) {
                    String line = el.getAsString().trim();
                    if (!line.isEmpty()) {
                        changes.add(line);
                    }
                }
            }
        }
        return changes;
    }

    /**
     * Сравнение версий: major.minor.patch[.sub...] и суффиксы.
     * Pre-release (beta/alpha/rc/dev/pre/snapshot) < базового релиза < hotfix/fix/patch и прочих пост-релизных меток.
     * Возвращает true, только если remote строго новее current.
     */
    public static boolean isNewerVersion(String current, String remote) {
        SemVer curVer = SemVer.parse(current);
        SemVer remVer = SemVer.parse(remote);
        if (curVer == null || remVer == null) return false;
        return remVer.compareTo(curVer) > 0;
    }

    private static String stripPrefix(String v) {
        if (v == null) return "0.0.0";
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        return s;
    }

    public static URI parseHttpUri(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return null;
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                return uri;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private record SemVer(int[] numbers, int stage, String suffix) implements Comparable<SemVer> {
        private static final int STAGE_PRE = -1;
        private static final int STAGE_BASE = 0;
        private static final int STAGE_POST = 1;

        static SemVer parse(String raw) {
            if (raw == null || raw.isBlank()) return null;
            String s = stripPrefix(raw);
            int plusIdx = s.indexOf('+');
            if (plusIdx >= 0) {
                s = s.substring(0, plusIdx);
            }
            s = s.trim();

            String suf = "";
            int sepIdx = findSuffixSeparator(s);
            if (sepIdx >= 0) {
                suf = s.substring(sepIdx + 1).trim();
                s = s.substring(0, sepIdx).trim();
            }

            String[] parts = s.split("\\.");
            if (parts.length == 0) return null;
            int[] nums = new int[Math.max(3, parts.length)];
            try {
                for (int i = 0; i < parts.length; i++) {
                    nums[i] = parts[i].isEmpty() ? 0 : Integer.parseInt(parts[i]);
                }
            } catch (NumberFormatException e) {
                return null;
            }

            int st = classifyStage(suf);
            return new SemVer(nums, st, suf);
        }

        private static int findSuffixSeparator(String s) {
            int dash = s.indexOf('-');
            int space = s.indexOf(' ');
            if (dash >= 0 && space >= 0) return Math.min(dash, space);
            return Math.max(dash, space);
        }

        private static int classifyStage(String suf) {
            if (suf == null || suf.isEmpty()) return STAGE_BASE;
            String lower = suf.toLowerCase(java.util.Locale.ROOT);
            if (startsWithPreTag(lower, "beta")
                    || startsWithPreTag(lower, "alpha")
                    || startsWithPreTag(lower, "rc")
                    || startsWithPreTag(lower, "dev")
                    || startsWithPreTag(lower, "pre")
                    || startsWithPreTag(lower, "snapshot")) {
                return STAGE_PRE;
            }
            // hotfix, fix, patch и любые именные пост-релизные суффиксы новее базовой версии
            return STAGE_POST;
        }

        private static boolean startsWithPreTag(String lower, String tag) {
            if (!lower.startsWith(tag)) return false;
            if (lower.length() == tag.length()) return true;
            char next = lower.charAt(tag.length());
            return !Character.isLetter(next);
        }

        @Override
        public int compareTo(SemVer other) {
            int maxNums = Math.max(this.numbers.length, other.numbers.length);
            for (int i = 0; i < maxNums; i++) {
                int a = i < this.numbers.length ? this.numbers[i] : 0;
                int b = i < other.numbers.length ? other.numbers[i] : 0;
                if (a != b) return Integer.compare(a, b);
            }

            if (this.stage != other.stage) {
                return Integer.compare(this.stage, other.stage);
            }
            if (this.stage == STAGE_BASE) return 0;

            List<String> a = tokenizeSuffix(this.suffix);
            List<String> b = tokenizeSuffix(other.suffix);
            int len = Math.min(a.size(), b.size());
            for (int i = 0; i < len; i++) {
                String ta = a.get(i);
                String tb = b.get(i);
                boolean aNum = isDigitsOnly(ta);
                boolean bNum = isDigitsOnly(tb);
                if (aNum && bNum) {
                    int cmp = compareNumericStrings(ta, tb);
                    if (cmp != 0) return cmp;
                } else if (aNum != bNum) {
                    return aNum ? -1 : 1;
                } else {
                    int cmp = ta.compareToIgnoreCase(tb);
                    if (cmp != 0) return cmp;
                }
            }
            return Integer.compare(a.size(), b.size());
        }

        private static List<String> tokenizeSuffix(String s) {
            List<String> tokens = new ArrayList<>();
            if (s == null || s.isEmpty()) return tokens;
            StringBuilder cur = new StringBuilder();
            int prevType = 0; // 1 = digit, 2 = letter
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch == '.' || ch == '-' || ch == '_' || ch == ' ') {
                    if (!cur.isEmpty()) {
                        tokens.add(cur.toString());
                        cur.setLength(0);
                    }
                    prevType = 0;
                    continue;
                }
                int type = Character.isDigit(ch) ? 1 : 2;
                if (prevType != 0 && prevType != type && !cur.isEmpty()) {
                    tokens.add(cur.toString());
                    cur.setLength(0);
                }
                cur.append(ch);
                prevType = type;
            }
            if (!cur.isEmpty()) {
                tokens.add(cur.toString());
            }
            return tokens;
        }

        private static boolean isDigitsOnly(String s) {
            if (s == null || s.isEmpty()) return false;
            for (int i = 0; i < s.length(); i++) {
                if (!Character.isDigit(s.charAt(i))) return false;
            }
            return true;
        }

        private static int compareNumericStrings(String a, String b) {
            try {
                return Long.compare(Long.parseLong(a), Long.parseLong(b));
            } catch (NumberFormatException e) {
                return a.compareTo(b);
            }
        }
    }
}
