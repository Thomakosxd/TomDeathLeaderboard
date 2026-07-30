package thomas.tomDeathLeaderboard;

import net.kyori.adventure.text.Component;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class TomDeathLeaderboard extends JavaPlugin implements Listener {

    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, Integer> deathFileMap = new HashMap<>();
    private final Set<UUID> hiddenScoreboardPlayers = new HashSet<>();

    private Scoreboard scoreboard;
    private Objective objective;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);

        saveDefaultConfig();
        createDataConfig();
        loadDeathData();

        try {
            int pluginId = 31951;
            new Metrics(this, pluginId);
        } catch (Exception ignored) {}

        UpdateChecker updater = new UpdateChecker(this, "tomdeathleaderboard");
        updater.checkForUpdates();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new TomDeathExpansion(this).register();
            getLogger().info("Successfully hooked into PlaceholderAPI!");
        }

        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
            setupScoreboard();
            updateScoreboard();
        }

        registerCommands();

        String version = getPluginMeta().getVersion();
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

    private void registerCommands() {
        PluginCommands handler = new PluginCommands(this);

        if (getCommand("topdeaths") != null) {
            getCommand("topdeaths").setExecutor(handler);
        }
        if (getCommand("deaths") != null) {
            getCommand("deaths").setExecutor(handler);
            getCommand("deaths").setTabCompleter(handler);
        }
        if (getCommand("deathadmin") != null) {
            getCommand("deathadmin").setExecutor(handler);
            getCommand("deathadmin").setTabCompleter(handler);
        }
    }

    public int getDeaths(UUID uuid) {
        return deathFileMap.getOrDefault(uuid, 0);
    }

    public void setDeaths(UUID uuid, String name, int amount) {
        deathFileMap.put(uuid, amount);
        dataConfig.set("deaths." + uuid + ".name", name);
        dataConfig.set("deaths." + uuid + ".count", amount);
        saveDataConfig();
    }

    public Set<UUID> getHiddenScoreboardPlayers() {
        return hiddenScoreboardPlayers;
    }

    public Scoreboard getScoreboard() {
        return scoreboard;
    }

    public FileConfiguration getDataConfig() {
        return dataConfig;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID uuid = player.getUniqueId();

        int currentDeaths = deathFileMap.getOrDefault(uuid, 0) + 1;
        setDeaths(uuid, player.getName(), currentDeaths);

        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
            updateScoreboard();
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true) && scoreboard != null) {
            if (!hiddenScoreboardPlayers.contains(player.getUniqueId())) {
                player.setScoreboard(scoreboard);
            }
        }
    }

    public void setupScoreboard() {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        scoreboard = manager.getNewScoreboard();
        String title = getConfig().getString("scoreboard-leaderboard.title", "&6&lServer Leaderboard").replace("&", "§");
        objective = scoreboard.registerNewObjective("topdeaths", Criteria.DUMMY, Component.text(title));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    public void updateScoreboard() {
        if (objective == null || scoreboard == null) return;

        for (String entry : scoreboard.getEntries()) {
            scoreboard.resetScores(entry);
        }

        int maxSlots = getConfig().getInt("scoreboard-leaderboard.slots", 10);
        List<Map.Entry<UUID, Integer>> sortedDeaths = getSortedDeaths(maxSlots);

        if (sortedDeaths.isEmpty()) {
            Score score = objective.getScore("No deaths yet");
            score.setScore(0);
            return;
        }

        for (Map.Entry<UUID, Integer> entry : sortedDeaths) {
            String playerName = dataConfig.getString("deaths." + entry.getKey() + ".name", "Unknown");
            Score score = objective.getScore(playerName);
            score.setScore(entry.getValue());
        }
    }

    public List<Map.Entry<UUID, Integer>> getSortedDeaths(int limit) {
        return deathFileMap.entrySet().stream()
                .sorted((b, a) -> a.getValue().compareTo(b.getValue()))
                .limit(limit)
                .toList();
    }

    public void createDataConfig() {
        dataFile = new File(getDataFolder(), "deathdata.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Error creating deathdata.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void saveDataConfig() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data to deathdata.yml: " + e.getMessage());
        }
    }

    public void loadDeathData() {
        deathFileMap.clear();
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

    public void saveDeathData() {
        for (Map.Entry<UUID, Integer> entry : deathFileMap.entrySet()) {
            String uuidStr = entry.getKey().toString();
            dataConfig.set("deaths." + uuidStr + ".count", entry.getValue());
        }
        saveDataConfig();
    }
}