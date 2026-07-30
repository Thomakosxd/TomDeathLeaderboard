package thomas.tomDeathLeaderboard;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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

        if (params.equalsIgnoreCase("deaths")) {
            return String.valueOf(plugin.getDeaths(player.getUniqueId()));
        }

        if (params.toLowerCase().startsWith("top_name_")) {
            try {
                int pos = Integer.parseInt(params.substring(9));
                List<Map.Entry<UUID, Integer>> top = plugin.getSortedDeaths(pos);
                if (top.size() >= pos) {
                    UUID uuid = top.get(pos - 1).getKey();
                    return plugin.getDataConfig().getString("deaths." + uuid + ".name", "Unknown");
                }
                return "None";
            } catch (NumberFormatException e) {
                return null;
            }
        }

        if (params.toLowerCase().startsWith("top_deaths_")) {
            try {
                int pos = Integer.parseInt(params.substring(11));
                List<Map.Entry<UUID, Integer>> top = plugin.getSortedDeaths(pos);
                if (top.size() >= pos) {
                    return String.valueOf(top.get(pos - 1).getValue());
                }
                return "0";
            } catch (NumberFormatException e) {
                return null;
            }
        }

        return null;
    }
}