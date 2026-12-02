package org.crebs.coreui.menu.listener;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.crebs.coreui.CoreUi;
import org.crebs.coreui.paper.PaperViewer;
import org.crebs.coreui.platform.TextPrompt;

public final class MenuListener implements Listener {
    private final CoreUi plugin;

    public MenuListener(CoreUi plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(PlayerCustomClickEvent event) {
        if (!event.getIdentifier().namespace().equals("coreui")) {
            return;
        }
        if (!(event.getCommonConnection() instanceof PlayerGameConnection connection)) {
            return;
        }
        var response = event.getDialogResponseView();
        String text = response == null ? null : response.getText(TextPrompt.INPUT_KEY);
        Runnable handle = () -> {
            var player = connection.getPlayer();
            if (player.isOnline()) {
                plugin.getRuntime().handleClick(new PaperViewer(player), event.getIdentifier(), text);
            }
        };
        if (event.isAsynchronous()) {
            plugin.getServer().getScheduler().runTask(plugin, handle);
        } else {
            handle.run();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getRuntime().disconnect(new PaperViewer(event.getPlayer()));
    }
}
