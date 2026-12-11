package org.enthusia.teleport.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.enthusia.teleport.EnthusiaTeleportPlugin;
import org.enthusia.teleport.home.BedHome;
import org.enthusia.teleport.home.Home;
import org.enthusia.teleport.home.HomeManager;
import org.enthusia.teleport.player.TeleportPresence;
import org.enthusia.teleport.request.TeleportRequestManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static org.enthusia.teleport.command.CommandStrings.ignoresEqualCase;

public class TeleportTabCompleter implements TabCompleter {
    private static final int NO_ARGUMENTS = 0;
    private static final int FIRST_ARGUMENT = 1;
    private static final int SECOND_ARGUMENT = 2;
    private static final int THIRD_ARGUMENT = 3;
    private static final int FOURTH_ARGUMENT = 4;
    private static final List<String> ETELEPORT_OPTIONS = Arrays.asList("reload", "performance", "homes");
    private static final List<String> ETELEPORT_HOME_ACTIONS = Arrays.asList("clear", "del", "tp");
    private static final List<String> BED_ACTIONS = Arrays.asList("list", "manage", "delete", "rename", "help");

    private final EnthusiaTeleportPlugin plugin;

    public TeleportTabCompleter(EnthusiaTeleportPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "tpa", "tpask", "tpahere", "invsee", "inventorysee", "endersee", "enderview" ->
                    tabPlayers(sender, args, 0);
            case "tpaccept", "tpyes", "tpadeny", "tpno" -> tabIncomingRequests(sender, args, 0);
            case "tpignore" -> tabTpIgnore(sender, args);
            case "home" -> tabHome(sender, args);
            case "homes" -> tabHomes(sender, args);
            case "delhome" -> tabDelHome(sender, args);
            case "bed" -> tabBed(sender, args);
            case "tppos" -> tabTppos(args);
            case "tpo" -> tabOfflinePlayers(args);
            case "eteleport" -> tabEteleport(args);
            case "ahome", "adminhome" -> tabAdminHome(args);
            default -> Collections.emptyList();
        };
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private List<String> tabPlayers(CommandSender sender, String[] args, int argIndex) {
        if (args.length == NO_ARGUMENTS || args.length - 1 != argIndex) return Collections.emptyList();

        String prefix = args[argIndex].toLowerCase(Locale.ROOT);

        return Bukkit.getOnlinePlayers().stream()
                .filter(candidate -> !(sender instanceof Player viewer) || TeleportPresence.visibleTo(viewer, candidate))
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    private List<String> tabTpIgnore(CommandSender sender, String[] args) {
        if (!(sender instanceof Player viewer)) {
            return Collections.emptyList();
        }

        if (args.length == FIRST_ARGUMENT) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> suggestions = new ArrayList<>();

            if ("list".startsWith(prefix)) {
                suggestions.add("list");
            }

            suggestions.addAll(
                    Bukkit.getOnlinePlayers().stream()
                            .filter(candidate -> TeleportPresence.visibleTo(viewer, candidate))
                            .map(Player::getName)
                            .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                            .sorted(String.CASE_INSENSITIVE_ORDER)
                            .collect(Collectors.toList())
            );

            return suggestions;
        }

        return Collections.emptyList();
    }

    private List<String> tabHome(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        HomeManager hm = plugin.getHomeManager();

        if (args.length == FIRST_ARGUMENT) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return hm.getHomes(player.getUniqueId()).stream()
                    .map(Home::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toList());
        }

        if (args.length == SECOND_ARGUMENT) {
            String second = args[1].toLowerCase(Locale.ROOT);
            if ("force".startsWith(second)) {
                return Collections.singletonList("force");
            }
        }

        return Collections.emptyList();
    }

    private List<String> tabHomes(CommandSender sender, String[] args) {
        if (args.length != FIRST_ARGUMENT || !sender.hasPermission("enthusia.teleport.admin.homes.view")) {
            return Collections.emptyList();
        }
        return plugin.getOfflineNameCache().suggest(args[0].toLowerCase(Locale.ROOT), false);
    }

    private List<String> tabDelHome(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        if (args.length != FIRST_ARGUMENT) return Collections.emptyList();

        String prefix = args[0].toLowerCase(Locale.ROOT);
        HomeManager hm = plugin.getHomeManager();

        return hm.getHomes(player.getUniqueId()).stream()
                .map(Home::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    private List<String> tabBed(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        if (args.length == FIRST_ARGUMENT) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> suggestions = BED_ACTIONS.stream()
                    .filter(option -> option.startsWith(prefix))
                    .collect(Collectors.toCollection(ArrayList::new));
            plugin.getBedHomeManager().getBeds(player.getUniqueId()).stream()
                    .map(BedHome::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(suggestions::add);
            return suggestions;
        }

        if (args.length == SECOND_ARGUMENT
                && (ignoresEqualCase(args[0], "delete")
                || ignoresEqualCase(args[0], "del")
                || ignoresEqualCase(args[0], "remove")
                || ignoresEqualCase(args[0], "rename"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return plugin.getBedHomeManager().getBeds(player.getUniqueId()).stream()
                    .map(BedHome::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toList());
        }

        return Collections.emptyList();
    }

    private List<String> tabTppos(String[] args) {
        if (args.length != FOURTH_ARGUMENT) return Collections.emptyList();

        String prefix = args[3].toLowerCase(Locale.ROOT);
        return Bukkit.getWorlds().stream()
                .map(World::getName)
                .filter(w -> w.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    private List<String> tabOfflinePlayers(String[] args) {
        if (args.length != FIRST_ARGUMENT) return Collections.emptyList();

        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getOfflineNameCache().suggest(prefix, true);
    }

    private List<String> tabIncomingRequests(CommandSender sender, String[] args, int argIndex) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }
        if (args.length == NO_ARGUMENTS || args.length - 1 != argIndex) return Collections.emptyList();

        String prefix = args[argIndex].toLowerCase(Locale.ROOT);
        TeleportRequestManager reqMgr = plugin.getRequestManager();

        return reqMgr.getIncomingRequests(player).stream()
                .map(req -> Bukkit.getPlayer(req.getSender()))
                .filter(candidate -> TeleportPresence.visibleTo(player, candidate))
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    private List<String> tabEteleport(String[] args) {
        if (args.length == FIRST_ARGUMENT) {
            return filterOptions(ETELEPORT_OPTIONS, args[0]);
        }

        if (args.length < SECOND_ARGUMENT || !ignoresEqualCase(args[0], "homes")) {
            return Collections.emptyList();
        }

        if (args.length == SECOND_ARGUMENT) {
            return filterOptions(ETELEPORT_HOME_ACTIONS, args[1]);
        }

        if (args.length == THIRD_ARGUMENT) {
            return plugin.getOfflineNameCache().suggest(args[2].toLowerCase(Locale.ROOT), false);
        }

        if (args.length == FOURTH_ARGUMENT && isHomeSpecificAdminAction(args[1])) {
            return tabAdminHomeNames(args[2], args[3]);
        }

        return Collections.emptyList();
    }

    private List<String> filterOptions(List<String> options, String prefix) {
        String normalizedPrefix = prefix.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.startsWith(normalizedPrefix))
                .collect(Collectors.toList());
    }

    private boolean isHomeSpecificAdminAction(String action) {
        return ignoresEqualCase(action, "del") || ignoresEqualCase(action, "tp");
    }

    private List<String> tabAdminHomeNames(String playerName, String homePrefix) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (target == null || (!target.isOnline() && !target.hasPlayedBefore())) {
            return Collections.emptyList();
        }

        String prefix = homePrefix.toLowerCase(Locale.ROOT);
        HomeManager hm = plugin.getHomeManager();
        return hm.getHomes(target.getUniqueId()).stream()
                .map(Home::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    private List<String> tabAdminHome(String[] args) {
        if (args.length != FIRST_ARGUMENT) return Collections.emptyList();
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getOfflineNameCache().suggest(prefix, false);
    }
}
