package thomas.tomDeathLeaderboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Optional;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SuppressWarnings("UnstableApiUsage")
public class UpdateChecker {

    private static final Pattern VERSION_NUMBER_PATTERN = Pattern.compile("\"version_number\"\\s*:\\s*\"([^\"]+)\"");

    private final JavaPlugin plugin;
    private final String modrinthSlug;

    public UpdateChecker(JavaPlugin plugin, String modrinthSlug) {
        this.plugin = plugin;
        this.modrinthSlug = modrinthSlug;
    }

    public void checkForUpdates() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                var url = URI.create("https://api.modrinth.com/v2/project/" + modrinthSlug + "/version").toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "TomDeathLeaderboard-Updater");

                try (Scanner scanner = new Scanner(conn.getInputStream())) {
                    if (!scanner.hasNext()) {
                        return;
                    }

                    String response = scanner.useDelimiter("\\A").next();
                    String currentVersion = plugin.getPluginMeta().getVersion();
                    Optional<String> latestVersion = findLatestNewerVersion(response, currentVersion);

                    latestVersion.ifPresent(version -> {
                        plugin.getLogger().warning("New version v" + version + " is available on Modrinth!");
                        registerJoinNotification(version);
                    });
                }
            } catch (Exception e) {
                plugin.getLogger().info("Update check skipped (Project might not be public yet).");
            }
        });
    }

    private Optional<String> findLatestNewerVersion(String response, String currentVersion) {
        Matcher matcher = VERSION_NUMBER_PATTERN.matcher(response);
        String latestNewerVersion = null;

        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (compareVersions(candidate, currentVersion) <= 0) {
                continue;
            }

            if (latestNewerVersion == null || compareVersions(candidate, latestNewerVersion) > 0) {
                latestNewerVersion = candidate;
            }
        }

        return Optional.ofNullable(latestNewerVersion);
    }

    private int compareVersions(String left, String right) {
        String[] leftParts = normalizeVersion(left).split("\\.");
        String[] rightParts = normalizeVersion(right).split("\\.");
        int maxLength = Math.max(leftParts.length, rightParts.length);

        for (int i = 0; i < maxLength; i++) {
            int leftPart = parseVersionPart(leftParts, i);
            int rightPart = parseVersionPart(rightParts, i);

            if (leftPart != rightPart) {
                return Integer.compare(leftPart, rightPart);
            }
        }

        return left.compareToIgnoreCase(right);
    }

    private String normalizeVersion(String version) {
        String normalized = version.trim();
        if (normalized.startsWith("v") || normalized.startsWith("V")) {
            return normalized.substring(1);
        }
        return normalized;
    }

    private int parseVersionPart(String[] parts, int index) {
        if (index >= parts.length) {
            return 0;
        }

        String digits = parts[index].replaceFirst("[^0-9].*$", "");
        if (digits.isEmpty()) {
            return 0;
        }

        return Integer.parseInt(digits);
    }

    private void registerJoinNotification(String latestVersion) {
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.getPluginManager().registerEvents(new Listener() {
                    @EventHandler
                    public void onJoin(PlayerJoinEvent event) {
                        if (!event.getPlayer().isOp()) {
                            return;
                        }

                        Component message = Component.text("[TomDeathLeaderboard] ", NamedTextColor.GOLD)
                                .append(Component.text("A new update (v" + latestVersion + ") is available! ", NamedTextColor.GREEN))
                                .append(Component.text("[Click to Download]", NamedTextColor.AQUA)
                                        .clickEvent(ClickEvent.openUrl("https://modrinth.com/plugin/" + modrinthSlug)));

                        event.getPlayer().sendMessage(message);
                    }
                }, plugin)
        );
    }
}