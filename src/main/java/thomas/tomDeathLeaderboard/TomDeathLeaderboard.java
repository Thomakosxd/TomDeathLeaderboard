package thomas.tomDeathLeaderboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;
import org.jetbrains.annotations.NotNull;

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

        // bStats
        try {
            int pluginId = 31951;
            new Metrics(this, pluginId);
        } catch (Exception ignored) {}

        // Update Checker
        UpdateChecker updater = new UpdateChecker(this, "tomdeathleaderboard");
        updater.checkForUpdates();

        // PlaceholderAPI Hook
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new TomDeathExpansion(this).register();
            getLogger().info("Successfully hooked into PlaceholderAPI!");
        }

        // Scoreboard Setup
        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
            setupScoreboard();
            updateScoreboard();
        }

        // Custom Startup Logs (TomExpensive Style)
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

    public int getDeaths(UUID uuid) {
        return deathFileMap.getOrDefault(uuid, 0);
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

        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
            updateScoreboard();
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer(); // Εδώ άλλαξε σε getPlayer()
        if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true) && scoreboard != null) {
            if (!hiddenScoreboardPlayers.contains(player.getUniqueId())) {
                player.setScoreboard(scoreboard);
            }
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {

        // ================= /topdeaths =================
        if (command.getName().equalsIgnoreCase("topdeaths")) {
            if (!sender.hasPermission("tomdeathleaderboard.view")) {
                sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
                return true;
            }

            List<Map.Entry<UUID, Integer>> sortedDeaths = getSortedDeaths(10);
            if (sortedDeaths.isEmpty()) {
                sender.sendMessage(Component.text("No deaths recorded yet on this server!", NamedTextColor.YELLOW));
                return true;
            }

            sender.sendMessage(Component.text("=== SERVER LEADERBOARD ===", NamedTextColor.GOLD));
            int rank = 1;
            for (Map.Entry<UUID, Integer> entry : sortedDeaths) {
                String playerName = dataConfig.getString("deaths." + entry.getKey() + ".name", "Unknown");
                sender.sendMessage(Component.text(rank + ". ", NamedTextColor.DARK_GRAY)
                        .append(Component.text(playerName, NamedTextColor.AQUA))
                        .append(Component.text(" - ", NamedTextColor.GRAY))
                        .append(Component.text(entry.getValue() + " deaths", NamedTextColor.RED)));
                rank++;
            }
            return true;
        }

        // ================= /deaths =================
        if (command.getName().equalsIgnoreCase("deaths")) {
            if (!sender.hasPermission("tomdeathleaderboard.view")) {
                sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
                return true;
            }

            if (args.length == 0) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Please specify a player: /deaths <player> (or use /deaths toggle)", NamedTextColor.RED));
                    return true;
                }
                int deaths = deathFileMap.getOrDefault(player.getUniqueId(), 0);
                player.sendMessage(Component.text("You have ", NamedTextColor.GREEN)
                        .append(Component.text(deaths, NamedTextColor.RED))
                        .append(Component.text(" deaths.", NamedTextColor.GREEN)));
                return true;
            }

            // Subcommand: TOGGLE
            if (args[0].equalsIgnoreCase("toggle")) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can toggle their scoreboard view.", NamedTextColor.RED));
                    return true;
                }
                UUID uuid = player.getUniqueId();
                if (hiddenScoreboardPlayers.contains(uuid)) {
                    hiddenScoreboardPlayers.remove(uuid);
                    if (scoreboard != null) player.setScoreboard(scoreboard);
                    player.sendMessage(Component.text("Scoreboard leaderboard is now visible.", NamedTextColor.GREEN));
                } else {
                    hiddenScoreboardPlayers.add(uuid);
                    player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                    player.sendMessage(Component.text("Scoreboard leaderboard is now hidden.", NamedTextColor.YELLOW));
                }
                return true;
            }

            OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
            int deaths = deathFileMap.getOrDefault(target.getUniqueId(), 0);
            sender.sendMessage(Component.text(target.getName() + " has ", NamedTextColor.GREEN)
                    .append(Component.text(deaths, NamedTextColor.RED))
                    .append(Component.text(" deaths.", NamedTextColor.GREEN)));
            return true;
        }

        // ================= /deathadmin =================
        if (command.getName().equalsIgnoreCase("deathadmin")) {
            if (!sender.hasPermission("tomdeathleaderboard.admin")) {
                sender.sendMessage(Component.text("You do not have permission to use admin commands.", NamedTextColor.RED));
                return true;
            }

            if (args.length == 0) {
                sender.sendMessage(Component.text("=== TomDeathLeaderboard Admin ===", NamedTextColor.GOLD));
                sender.sendMessage(Component.text("/deathadmin set <player> <amount> - Set player deaths", NamedTextColor.YELLOW));
                sender.sendMessage(Component.text("/deathadmin reset <player> - Reset player deaths", NamedTextColor.YELLOW));
                sender.sendMessage(Component.text("/deathadmin reload - Reload config files", NamedTextColor.YELLOW));
                return true;
            }

            if (args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                createDataConfig();
                loadDeathData();
                if (getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
                    setupScoreboard();
                    updateScoreboard();
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (!hiddenScoreboardPlayers.contains(p.getUniqueId())) p.setScoreboard(scoreboard);
                    }
                } else {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                    }
                }
                sender.sendMessage(Component.text("TomDeathLeaderboard config and data reloaded!", NamedTextColor.GREEN));
                return true;
            }

            if (args[0].equalsIgnoreCase("set")) {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /deathadmin set <player> <amount>", NamedTextColor.RED));
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                try {
                    int amount = Integer.parseInt(args[2]);
                    if (amount < 0) amount = 0;

                    deathFileMap.put(target.getUniqueId(), amount);
                    dataConfig.set("deaths." + target.getUniqueId() + ".name", target.getName());
                    dataConfig.set("deaths." + target.getUniqueId() + ".count", amount);
                    saveDataConfig();
                    updateScoreboard();

                    sender.sendMessage(Component.text("Successfully set " + target.getName() + "'s deaths to " + amount + ".", NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("Invalid amount number.", NamedTextColor.RED));
                }
                return true;
            }

            if (args[0].equalsIgnoreCase("reset")) {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /deathadmin reset <player>", NamedTextColor.RED));
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);

                deathFileMap.put(target.getUniqueId(), 0);
                dataConfig.set("deaths." + target.getUniqueId() + ".name", target.getName());
                dataConfig.set("deaths." + target.getUniqueId() + ".count", 0);
                saveDataConfig();
                updateScoreboard();

                sender.sendMessage(Component.text("Successfully reset " + target.getName() + "'s deaths to 0.", NamedTextColor.GREEN));
                return true;
            }
        }

        return false;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (command.getName().equalsIgnoreCase("deaths")) {
            if (args.length == 1) {
                if ("toggle".startsWith(args[0].toLowerCase())) {
                    completions.add("toggle");
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                        completions.add(player.getName());
                    }
                }
            }
        }

        if (command.getName().equalsIgnoreCase("deathadmin")) {
            if (!sender.hasPermission("tomdeathleaderboard.admin")) return completions;

            if (args.length == 1) {
                List<String> subCommands = Arrays.asList("set", "reset", "reload");
                for (String sub : subCommands) {
                    if (sub.startsWith(args[0].toLowerCase())) completions.add(sub);
                }
            } else if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("reset"))) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) completions.add(player.getName());
                }
            }
        }

        return completions;
    }

    private void setupScoreboard() {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        scoreboard = manager.getNewScoreboard();
        String title = getConfig().getString("scoreboard-leaderboard.title", "&6&lServer Leaderboard").replace("&", "§");
        objective = scoreboard.registerNewObjective("topdeaths", Criteria.DUMMY, Component.text(title));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    private void updateScoreboard() {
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

    private List<Map.Entry<UUID, Integer>> getSortedDeaths(int limit) {
        return deathFileMap.entrySet().stream()
                .sorted((b, a) -> a.getValue().compareTo(b.getValue()))
                .limit(limit)
                .toList();
    }

    private void createDataConfig() {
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

    private void saveDataConfig() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data to deathdata.yml: " + e.getMessage());
        }
    }

    private void loadDeathData() {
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

    private void saveDeathData() {
        for (Map.Entry<UUID, Integer> entry : deathFileMap.entrySet()) {
            String uuidStr = entry.getKey().toString();
            dataConfig.set("deaths." + uuidStr + ".count", entry.getValue());
        }
        saveDataConfig();
    }
}