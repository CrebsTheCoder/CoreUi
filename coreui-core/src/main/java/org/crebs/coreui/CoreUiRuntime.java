package org.crebs.coreui;

import net.kyori.adventure.key.Key;
import org.crebs.coreui.menu.CoreMenu;
import org.crebs.coreui.menu.element.DropdownElement;
import org.crebs.coreui.menu.element.MenuElement;
import org.crebs.coreui.menu.element.TextInputElement;
import org.crebs.coreui.menu.render.MenuRenderer;
import org.crebs.coreui.menu.session.MenuSession;
import org.crebs.coreui.menu.session.MenuValues;
import org.crebs.coreui.menu.style.ThemeColour;
import org.crebs.coreui.platform.MenuPlatform;
import org.crebs.coreui.platform.MenuViewer;
import org.crebs.coreui.platform.TextPrompt;
import java.util.*;
import java.util.logging.Logger;

public final class CoreUiRuntime implements AutoCloseable {
    private final Map<UUID, MenuSession> sessions = new HashMap<>();
    private final Map<UUID, MenuViewer> viewers = new HashMap<>();
    private final Map<UUID, ThemeColour> themes = new HashMap<>();
    private final Map<UUID, Map<String, MenuValues>> rememberedValues = new HashMap<>();
    private record PendingText(MenuSession session, TextInputElement input, TextPrompt prompt) {}

    private final Map<UUID, PendingText> textPrompts = new HashMap<>();
    private final MenuRenderer renderer = new MenuRenderer();
    private final MenuPlatform platform;
    private final Logger logger;

    public CoreUiRuntime(MenuPlatform platform, Logger logger) {
        this.platform = Objects.requireNonNull(platform);
        this.logger = Objects.requireNonNull(logger);
    }

    public void open(MenuViewer player, CoreMenu menu) {
        platform.requireThread();
        MenuSession previous = sessions.get(player.id());
        remember(player.id());
        MenuValues saved = menu.remembersValues() ? rememberedValues.getOrDefault(player.id(), Map.of()).getOrDefault(menu.getId(), MenuValues.EMPTY) : MenuValues.EMPTY;
        MenuSession session = new MenuSession(menu, saved);
        draw(player, session);
        sessions.put(player.id(), session);
        viewers.put(player.id(), player);
        textPrompts.remove(player.id());
        if (previous != null) {
            CoreMenu outgoing = previous.getMenu();
            notifyLifecycle(outgoing, () -> outgoing.closed(player));
            notifyLifecycle(outgoing, () -> outgoing.switched(player, menu));
        }
        if (sessions.get(player.id()) == session) notifyLifecycle(menu, () -> menu.opened(player));
    }

    public Optional<MenuSession> getSession(MenuViewer player) {
        platform.requireThread();
        return Optional.ofNullable(sessions.get(player.id()));
    }

    public void refresh(MenuViewer player) {
        platform.requireThread();
        MenuSession session = sessions.get(player.id());
        if (session == null) {
            return;
        }
        // redraw brings the menu back, so ignore replies from the old text dialog
        textPrompts.remove(player.id());
        session.touch();
        draw(player, session);
    }

    private void draw(MenuViewer player, MenuSession session) {
        platform.show(player, renderer.render(session, platform.tick(player)));
    }

    public void updateElement(MenuViewer player, MenuElement replacement) {
        platform.requireThread();
        MenuSession session = sessions.get(player.id());
        if (session == null) throw new IllegalStateException("Viewer has no open menu");
        session.replaceElement(replacement);
        if (replacement.visibleOn(session.getActivePage())) refresh(player);
    }

    public void navigate(MenuViewer player, String page) {
        platform.requireThread();
        MenuSession session = sessions.get(player.id());
        if (session != null) {
            session.navigate(page);
            refresh(player);
        }
    }

    public void focus(MenuViewer player, String elementId) {
        platform.requireThread();
        MenuSession session = sessions.get(player.id());
        if (session != null) {
            session.focus(elementId);
            refresh(player);
        }
    }

    public ThemeColour getTheme(MenuViewer player) {
        platform.requireThread();
        return themes.getOrDefault(player.id(), ThemeColour.LIGHT);
    }

    public void setTheme(MenuViewer player, ThemeColour theme) {
        platform.requireThread();
        themes.put(player.id(), Objects.requireNonNull(theme));
        MenuSession session = sessions.get(player.id());
        if (session != null) {
            session.setTheme(theme);
        }
    }

    public void close(MenuViewer player) {
        platform.requireThread();
        platform.close(player);
        removeSession(player);
    }

    public void removeSession(MenuViewer player) {
        platform.requireThread();
        remember(player.id());
        MenuSession removed = sessions.remove(player.id());
        viewers.remove(player.id());
        textPrompts.remove(player.id());
        if (removed != null) {
            CoreMenu menu = removed.getMenu();
            notifyLifecycle(menu, () -> menu.closed(player));
        }
    }

    private void notifyLifecycle(CoreMenu menu, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            logger.log(java.util.logging.Level.SEVERE, "Menu lifecycle callback failed: " + menu.getId(), exception);
        }
    }

    private void remember(UUID playerId) {
        MenuSession session = sessions.get(playerId);
        if (session != null && session.getMenu().remembersValues()) {
            rememberedValues.computeIfAbsent(playerId, ignored -> new HashMap<>())
                    .put(session.getMenu().getId(), session.snapshot());
        }
    }

    public void handleClick(MenuViewer player, Key key) {
        handleClick(player, key, null);
    }

    public void handleClick(MenuViewer player, Key key, String text) {
        platform.requireThread();
        MenuSession session = sessions.get(player.id());
        if (session == null) {
            return;
        }
        if (session.expired() || key.equals(MenuRenderer.CLOSE)) {
            close(player);
            return;
        }
        PendingText pending = textPrompts.get(player.id());
        if (pending != null) {
            finishText(player, key, text, pending);
            return;
        }
        if (!session.getPressedId().isEmpty()) {
            return;
        }
        session.renderTick(platform.tick(player));
        MenuSession.Interaction interaction = session.consumeClick(key);
        if (interaction == null) {
            return;
        }
        MenuElement element = session.element(interaction.elementId());
        if (element instanceof TextInputElement input) {
            TextPrompt prompt = new TextPrompt(input.properties().label(), session.textValue(input), input.maxLength(),
                    Key.key("coreui", "text/submit/" + UUID.randomUUID()), Key.key("coreui", "text/cancel/" + UUID.randomUUID()));
            platform.showTextPrompt(player, prompt);
            textPrompts.put(player.id(), new PendingText(session, input, prompt));
            return;
        }
        session.press(interaction.elementId(), interaction.part());
        if (element instanceof DropdownElement) {
            release(player, session, interaction);
            return;
        }
        refresh(player);
        platform.schedule(player, () -> release(player, session, interaction), 2L);
    }

    private void finishText(MenuViewer player, Key key, String text, PendingText pending) {
        boolean submit = key.equals(pending.prompt().submit());
        if (!submit && !key.equals(pending.prompt().cancel())) return;
        MenuSession session = pending.session();
        textPrompts.remove(player.id());
        TextInputElement input = pending.input();
        if (submit && input.accepts(text) && !text.equals(session.textValue(input))) {
            session.setTextValue(input, text);
            try {
                input.onChange().accept(player, text);
            } catch (RuntimeException exception) {
                logger.log(java.util.logging.Level.SEVERE, "Text input callback failed: " + input.id(), exception);
            }
        }
        if (sessions.get(player.id()) == session && player.online()) refresh(player);
    }

    private void release(MenuViewer player, MenuSession session, MenuSession.Interaction interaction) {
        if (sessions.get(player.id()) != session || !player.online()) {
            return;
        }
        if (!session.getPressedId().equals(interaction.elementId())) {
            return;
        }
        session.release();
        try {
            session.renderTick(platform.tick(player));
            interaction.callback().accept(player);
            if (sessions.get(player.id()) == session && player.online()) {
                refresh(player);
            }
        } catch (RuntimeException exception) {
            logger.log(java.util.logging.Level.SEVERE, "Menu click failed: " + interaction.elementId(), exception);
            if (sessions.get(player.id()) == session) {
                close(player);
            }
        }
    }

    public void expireSessions() {
        platform.requireThread();
        for (MenuViewer viewer : List.copyOf(viewers.values())) {
            MenuSession session = sessions.get(viewer.id());
            if (!viewer.online()) disconnect(viewer);
            else if (session != null && session.expired()) close(viewer);
        }
    }

    public void disconnect(MenuViewer viewer) {
        platform.requireThread();
        removeSession(viewer);
    }

    @Override
    public void close() {
        platform.requireThread();
        for (MenuViewer viewer : List.copyOf(viewers.values())) {
            if (viewer.online()) close(viewer);
            else disconnect(viewer);
        }
        sessions.clear();
        viewers.clear();
        rememberedValues.clear();
        themes.clear();
    }
}
