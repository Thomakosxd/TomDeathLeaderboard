package thomas.tomDeathLeaderboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class TomDeathLeaderboard extends JavaPlugin implements Listener {

    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, Integer> deathFileMap = new HashMap<>();

    @Override
    public void onEnable() {
        // Register Events
        getServer().getPluginManager().registerEvents(this, this);

        // Load Files
        createDataConfig();
        loadDeathData();

        // bStats Integration (ID: 31951)
        try {
            int pluginId = 31951;
            new Metrics(this, pluginId);
        } catch (Exception e) {
            // Silent catch or minimal logging to keep console clean
        }

        // Modrinth Update Checker
        UpdateChecker updater = new UpdateChecker(this, "tomdeathleaderboard");
        updater.checkForUpdates();

        // Custom Startup Logs matching TomExpensive style
        String version = getPluginMeta().getVersion();
        getLogger().info("Enabling TomDeathLeaderboard v" + version);
        getLogger().info("*********************************");
        getLogger().info("     TomDeathLeaderboard v" + version);
        getLogger().info("  Death leaderboards are READY!");
        getLogger().info("*********************************");
    }

    @Override
    public void onDisable() {
        saveDeathData();
        getLogger().info("TomDeathLeaderboard data saved and disabled.");
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID uuid = player.getUniqueId();

        int currentDeaths = deathFileMap.getOrDefault(uuid, 0) + 1;
        deathFileMap.put(uuid, currentDeaths);

        dataConfig.set("deaths." + uuid + ".name", player.getName());
        dataConfig.set("deaths." + uuid + ".count", currentDeaths);
        saveDataConfig();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("topdeaths")) return false;

        List<Map.Entry<UUID, Integer>> sortedDeaths = deathFileMap.entrySet().stream()
                .sorted((b, a) -> a.getValue().compareTo(b.getValue()))
                .limit(10)
                .toList();

        if (sortedDeaths.isEmpty()) {
            sender.sendMessage(Component.text("No deaths recorded yet on this server!", NamedTextColor.YELLOW));
            return true;
        }

        Component header = Component.text("=== TOM'S DEATH LEADERBOARD ===", NamedTextColor.GOLD);
        sender.sendMessage(header);

        int rank = 1;
        for (Map.Entry<UUID, Integer> entry : sortedDeaths) {
            String uuidStr = entry.getKey().toString();
            String playerName = dataConfig.getString("deaths." + uuidStr + ".name", "Unknown");
            int deaths = entry.getValue();

            Component entryLine = Component.text(rank + ". ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(playerName, NamedTextColor.AQUA))
                    .append(Component.text(" - ", NamedTextColor.GRAY))
                    .append(Component.text(deaths + " deaths", NamedTextColor.RED));

            sender.sendMessage(entryLine);
            rank++;
        }

        return true;
    }

    private void createDataConfig() {
        dataFile = new File(getDataFolder(), "deathdata.yml");
        if (!dataFile.exists()) {
            boolean dirsCreated = dataFile.getParentFile().mkdirs();
            if (!dirsCreated && !dataFile.getParentFile().exists()) {
                getLogger().severe("Could not create plugin data folder!");
            }
            try {
                boolean fileCreated = dataFile.createNewFile();
                if (!fileCreated) {
                    getLogger().warning("Data file already existed or could not be created.");
                }
            } catch (IOException e) {
                getLogger().severe("Error creating deathdata.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveDataConfig() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data to deathdata.yml: " + e.getMessage());
        }
    }

    private void loadDeathData() {
        var section = dataConfig.getConfigurationSection("deaths");
        if (section == null) return;

        for (String uuidStr : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                int count = dataConfig.getInt("deaths." + uuidStr + ".count");
                deathFileMap.put(uuid, count);
            } catch (IllegalArgumentException e) {
                getLogger().warning("Invalid UUID found in config: " + uuidStr);
            }
        }
    }

    private void saveDeathData() {
        for (Map.Entry<UUID, Integer> entry : deathFileMap.entrySet()) {
            String uuidStr = entry.getKey().toString();
            dataConfig.set("deaths." + uuidStr + ".count", entry.getValue());
        }
        saveDataConfig();
    }
}