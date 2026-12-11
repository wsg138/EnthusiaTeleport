package org.enthusia.teleport.player;

import org.bukkit.entity.Player;

public final class TeleportPresence {
    private TeleportPresence() {
    }

    public static boolean visibleTo(Player viewer, Player target) {
        return target != null && target.isOnline() && !hidden(target) && viewer.canSee(target);
    }

    public static boolean hidden(Player player) {
        return hasFlag(player, "enthusiastaff:hidden_presence")
                || hasFlag(player, "vanish") || hasFlag(player, "vanished");
    }

    private static boolean hasFlag(Player player, String key) {
        return player.getMetadata(key).stream().anyMatch(value ->
                value != null && (value.asBoolean() || "true".equalsIgnoreCase(value.asString())));
    }
}
