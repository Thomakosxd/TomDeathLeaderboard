package thomas.tomDeathLeaderboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PluginCommands implements CommandExecutor, TabCompleter {

    private final TomDeathLeaderboard plugin;

    public PluginCommands(TomDeathLeaderboard plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {

        if (command.getName().equalsIgnoreCase("topdeaths")) {
            if (!sender.hasPermission("tomdeathleaderboard.view")) {
                sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
                return true;
            }

            List<Map.Entry<UUID, Integer>> sortedDeaths = plugin.getSortedDeaths(10);
            if (sortedDeaths.isEmpty()) {
                sender.sendMessage(Component.text("No deaths recorded yet on this server!", NamedTextColor.YELLOW));
                return true;
            }

            sender.sendMessage(Component.text("=== SERVER LEADERBOARD ===", NamedTextColor.GOLD));
            int rank = 1;
            for (Map.Entry<UUID, Integer> entry : sortedDeaths) {
                String playerName = plugin.getDataConfig().getString("deaths." + entry.getKey() + ".name", "Unknown");
                sender.sendMessage(Component.text(rank + ". ", NamedTextColor.DARK_GRAY)
                        .append(Component.text(playerName, NamedTextColor.AQUA))
                        .append(Component.text(" - ", NamedTextColor.GRAY))
                        .append(Component.text(entry.getValue() + " deaths", NamedTextColor.RED)));
                rank++;
            }
            return true;
        }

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
                int deaths = plugin.getDeaths(player.getUniqueId());
                player.sendMessage(Component.text("You have ", NamedTextColor.GREEN)
                        .append(Component.text(deaths, NamedTextColor.RED))
                        .append(Component.text(" deaths.", NamedTextColor.GREEN)));
                return true;
            }

            if (args[0].equalsIgnoreCase("toggle")) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can toggle their scoreboard view.", NamedTextColor.RED));
                    return true;
                }
                UUID uuid = player.getUniqueId();
                if (plugin.getHiddenScoreboardPlayers().contains(uuid)) {
                    plugin.getHiddenScoreboardPlayers().remove(uuid);
                    if (plugin.getScoreboard() != null) player.setScoreboard(plugin.getScoreboard());
                    player.sendMessage(Component.text("Scoreboard leaderboard is now visible.", NamedTextColor.GREEN));
                } else {
                    plugin.getHiddenScoreboardPlayers().add(uuid);
                    player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                    player.sendMessage(Component.text("Scoreboard leaderboard is now hidden.", NamedTextColor.YELLOW));
                }
                return true;
            }

            OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
            int deaths = plugin.getDeaths(target.getUniqueId());
            sender.sendMessage(Component.text(target.getName() + " has ", NamedTextColor.GREEN)
                    .append(Component.text(deaths, NamedTextColor.RED))
                    .append(Component.text(" deaths.", NamedTextColor.GREEN)));
            return true;
        }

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
                plugin.reloadConfig();
                plugin.createDataConfig();
                plugin.loadDeathData();
                if (plugin.getConfig().getBoolean("scoreboard-leaderboard.enabled", true)) {
                    plugin.setupScoreboard();
                    plugin.updateScoreboard();
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (!plugin.getHiddenScoreboardPlayers().contains(p.getUniqueId())) {
                            p.setScoreboard(plugin.getScoreboard());
                        }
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
                    int amount = Math.max(0, Integer.parseInt(args[2]));
                    plugin.setDeaths(target.getUniqueId(), target.getName(), amount);
                    plugin.updateScoreboard();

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
                plugin.setDeaths(target.getUniqueId(), target.getName(), 0);
                plugin.updateScoreboard();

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
}