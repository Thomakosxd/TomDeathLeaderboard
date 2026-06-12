package thomas.tomDeathLeaderboard;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public class TomDeathExpansion extends PlaceholderExpansion {

    private final TomDeathLeaderboard plugin;

    public TomDeathExpansion(TomDeathLeaderboard plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getAuthor() {
        return "Thomas";
    }

    @Override
    public @NotNull String getIdentifier() {
        return "tomdeathleaderboard";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "0";

        // %tomdeathleaderboard_deaths%
        if (params.equalsIgnoreCase("deaths")) {
            return String.valueOf(plugin.getDeaths(player.getUniqueId()));
        }

        return null;
    }
}