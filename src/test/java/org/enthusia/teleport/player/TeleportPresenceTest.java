package org.enthusia.teleport.player;

import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TeleportPresenceTest {
    @Test
    void staffPresenceIsUnavailableEvenToAViewerWhoCanSeeTheEntity() {
        Player viewer = mock(Player.class);
        Player target = mock(Player.class);
        MetadataValue staffPresence = mock(MetadataValue.class);
        when(target.isOnline()).thenReturn(true);
        when(viewer.canSee(target)).thenReturn(true);
        when(target.getMetadata("enthusiastaff:hidden_presence")).thenReturn(List.of(staffPresence));

        assertTrue(TeleportPresence.visibleTo(viewer, target));
        when(staffPresence.asBoolean()).thenReturn(true);
        assertFalse(TeleportPresence.visibleTo(viewer, target));
        when(staffPresence.asBoolean()).thenReturn(false);
        when(viewer.canSee(target)).thenReturn(false);
        assertFalse(TeleportPresence.visibleTo(viewer, target));
    }
}
