package org.enthusia.teleport.home;

import java.util.ArrayDeque;
import java.util.UUID;
import java.util.stream.IntStream;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitScheduler;
import org.enthusia.teleport.EnthusiaTeleportPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HomeGuiPagingTest {
    private static final int NEXT = 53;
    private static final int BACK = 45;
    private final UUID owner = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final EnthusiaTeleportPlugin plugin = mock(EnthusiaTeleportPlugin.class, RETURNS_DEEP_STUBS);
    private final HomeGuiManager menu = new HomeGuiManager(plugin);
    private final ArrayDeque<Runnable> nextTick = new ArrayDeque<>();
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final MockedConstruction<ItemStack> icons = mockConstruction(ItemStack.class, (item, context) -> {
        if (context.arguments().getFirst() == Material.ARROW) {
            ItemMeta meta = mock(ItemMeta.class);
            when(item.getItemMeta()).thenReturn(meta);
        }
    });
    private Inventory top;

    @BeforeEach
    void setUp() {
        var scheduler = mock(BukkitScheduler.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> {
            nextTick.add(call.getArgument(1));
            return null;
        });
        bukkit.when(() -> Bukkit.getPlayer(owner)).thenReturn(player);
        bukkit.when(() -> Bukkit.createInventory(any(InventoryHolder.class), eq(54), anyString()))
                .thenAnswer(call -> {
                    InventoryHolder holder = call.getArgument(0);
                    var inventory = mock(Inventory.class);
                    when(inventory.getHolder()).thenReturn(holder);
                    when(inventory.getSize()).thenReturn(54);
                    return inventory;
                });
        when(plugin.getMessages().color(any())).thenReturn("Your Homes");
        when(player.isOnline()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(owner);
        var view = mock(InventoryView.class);
        when(view.getTopInventory()).thenAnswer(call -> top);
        when(player.getOpenInventory()).thenReturn(view);
        when(player.openInventory(any(Inventory.class))).thenAnswer(call -> {
            top = call.getArgument(0);
            return view;
        });
    }

    @AfterEach
    void releaseMocks() {
        icons.close();
        bukkit.close();
    }

    private void open(int count) {
        var homes = IntStream.rangeClosed(1, count)
                .mapToObj(i -> new Home(owner, "h" + i, "H" + i, "world", i, 70, 0, 0, 0, i))
                .toList();
        when(plugin.getHomeManager().getHomes(owner)).thenReturn(homes);
        menu.openHomeGui(player);
    }

    private void click(int slot) {
        var event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getInventory()).thenReturn(top);
        when(event.getRawSlot()).thenReturn(slot);
        menu.onInventoryClick(event);
        verify(event).setCancelled(true);
    }

    private HomeGuiHolder holder() {
        return (HomeGuiHolder) top.getHolder();
    }

    @Test
    void nextAndBackChangePagesOnlyOnTheNextTick() {
        open(55);
        var first = holder();
        assertEquals(45, first.visible.size());
        click(NEXT);
        assertSame(first, holder());
        assertEquals(1, nextTick.size());
        nextTick.remove().run();
        var second = holder();
        assertEquals(1, second.page);
        assertEquals(10, second.visible.size());
        assertEquals("H46", second.visible.getFirst().name());
        click(BACK);
        assertSame(second, holder());
        nextTick.remove().run();
        assertEquals(first.visible, holder().visible);
        assertTrue(nextTick.isEmpty());
    }

    @Test
    void lastSlotOfExactlyOneFullPageIsStillAHome() {
        open(54);
        when(plugin.getHomeManager().getHome(owner, "H54")).thenReturn(null);
        click(NEXT);
        verify(plugin.getHomeManager()).getHome(owner, "H54");
        assertTrue(nextTick.isEmpty());
    }

    enum Stale { CLOSED, REPLACED, DISCONNECTED, RECONNECTED }

    @ParameterizedTest
    @EnumSource(Stale.class)
    void staleClickCannotReplaceTheCurrentView(Stale stale) {
        open(55);
        click(NEXT);
        assertEquals(1, nextTick.size());
        Runnable invalidate = switch (stale) {
            case CLOSED -> () -> top = mock(Inventory.class);
            case REPLACED -> () -> menu.openHomeGui(player);
            case DISCONNECTED -> () -> when(player.isOnline()).thenReturn(false);
            case RECONNECTED -> () -> {
                var replacement = mock(Player.class);
                when(replacement.getUniqueId()).thenReturn(owner);
                bukkit.when(() -> Bukkit.getPlayer(owner)).thenReturn(replacement);
            };
        };
        invalidate.run();
        var expected = top;
        nextTick.remove().run();
        assertSame(expected, top);
        assertTrue(nextTick.isEmpty());
    }
}
