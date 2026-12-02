package org.crebs.coreui;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import org.crebs.coreui.menu.CoreMenu;
import net.kyori.adventure.text.Component;
import org.crebs.coreui.menu.element.ButtonElement;
import org.crebs.coreui.menu.element.Bounds;
import org.crebs.coreui.menu.element.CustomElement;
import org.crebs.coreui.menu.element.ElementProperties;
import org.crebs.coreui.menu.element.LabelElement;
import org.crebs.coreui.menu.element.TextInputElement;
import org.crebs.coreui.menu.style.MenuTheme;
import org.crebs.coreui.menu.element.ToggleElement;
import org.crebs.coreui.menu.style.ThemeColour;
import org.crebs.coreui.platform.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class CoreUiRuntimeTest {
    private final FakePlatform platform = new FakePlatform();
    private final CoreUiRuntime runtime = new CoreUiRuntime(platform, Logger.getAnonymousLogger());
    private final Viewer viewer = new Viewer(UUID.randomUUID());

    @Test
    void rendersAndDispatchesClicksWithoutBukkit() {
        AtomicInteger calls = new AtomicInteger();
        CoreMenu menu = CoreMenu.builder("test").title("Test").theme(ThemeColour.LIGHT)
            .button("button").position(10, 10).onClick(v -> {
                assertEquals(viewer.id(), v.id());
                calls.incrementAndGet();
            }).add().build();
        runtime.open(viewer, menu);
        assertNotNull(platform.frame);
        var session = runtime.getSession(viewer).orElseThrow();
        ButtonElement button = (ButtonElement) menu.getElements().getFirst();
        Key key = session.registerClick(button, button.onClick());
        runtime.handleClick(viewer, key);
        assertEquals(0, calls.get());
        platform.flush();
        assertEquals(1, calls.get());
        runtime.handleClick(viewer, key);
        platform.flush();
        assertEquals(1, calls.get());
    }

    @Test
    void delayedClickCannotAffectReplacementMenu() {
        AtomicInteger calls = new AtomicInteger();
        CoreMenu menu = toggleMenu();
        runtime.open(viewer, menu);
        var session = runtime.getSession(viewer).orElseThrow();
        Key key = session.registerClick(menu.getElements().getFirst(), v -> calls.incrementAndGet());
        runtime.handleClick(viewer, key);
        runtime.open(viewer, menu);
        platform.flush();
        assertEquals(0, calls.get());
    }

    @Test
    void remembersValuesAcrossReconnectAndKeepsViewersIsolated() {
        CoreMenu menu = toggleMenu();
        ToggleElement toggle = (ToggleElement) menu.getElements().getFirst();
        runtime.open(viewer, menu);
        runtime.getSession(viewer).orElseThrow().toggle(toggle);
        runtime.close(viewer);
        runtime.open(viewer, menu);
        assertTrue(runtime.getSession(viewer).orElseThrow().value(toggle));
        Viewer other = new Viewer(UUID.randomUUID());
        runtime.open(other, menu);
        assertFalse(runtime.getSession(other).orElseThrow().value(toggle));
        runtime.disconnect(viewer);
        runtime.open(viewer, menu);
        assertTrue(runtime.getSession(viewer).orElseThrow().value(toggle));
    }

    @Test
    void laysOutGroupsAndKeepsCustomElementsAndUpdatesViewerLocal() {
        record CustomLabel(ElementProperties properties) implements CustomElement {
            public void render(Canvas canvas) {
                canvas.text(0, 0, properties.label());
            }
        }
        var theme = new MenuTheme(ThemeColour.DARK, 0xFFEEAA, 0xFFDD88);
        CoreMenu menu = CoreMenu.builder("layout").title("Layout").menuTheme(theme)
            .row(8, 4, row -> {
                row.custom("custom", CustomLabel::new).size(30, 9).label("Hi").add();
                row.label("label", "Original").size(80, 9).add();
            })
            .column(0, 30, 8, 4, column -> {
                column.toggle("toggle").add();
                column.label("footer", "Footer").add();
            }).build();
        assertEquals(new Bounds(42, 8, 80, 9), menu.getElements().get(1).bounds());
        assertEquals(new Bounds(8, 75, 284, 9), menu.getElements().get(3).bounds());

        runtime.open(viewer, menu);
        Viewer other = new Viewer(UUID.randomUUID());
        runtime.open(other, menu);
        var session = runtime.getSession(viewer).orElseThrow();
        ToggleElement toggle = (ToggleElement) session.element("toggle");
        session.toggle(toggle);
        LabelElement updated = new LabelElement(new ElementProperties(
                "label", new Bounds(42, 8, 80, 9), "main", Component.text("Updated"), Component.empty()));
        runtime.updateElement(viewer, updated);
        assertSame(session, runtime.getSession(viewer).orElseThrow());
        assertEquals(theme, session.getMenuTheme());
        assertTrue(session.value(toggle));
        assertSame(updated, session.element("label"));
        assertSame(menu.getElements().get(1), runtime.getSession(other).orElseThrow().element("label"));
    }

    @Test
    void submitsAndCancelsTextWithOneUseKeysAndTracksMenuLifecycle() {
        List<String> events = new ArrayList<>();
        CoreMenu editor = CoreMenu.builder("editor").title("Editor").theme(ThemeColour.LIGHT).rememberValues()
            .onOpen(v -> events.add("open editor"))
            .onClose(v -> events.add("close editor"))
            .onSwitch((v, previous, next) -> events.add(previous.getId() + " -> " + next.getId()))
            .textInput("name").label("Name").maxLength(8)
                .onChange((v, value) -> events.add(value)).add().build();
        runtime.open(viewer, editor);
        var session = runtime.getSession(viewer).orElseThrow();
        TextInputElement input = (TextInputElement) session.element("name");
        runtime.handleClick(viewer, session.registerClick(input, v -> fail("Expected text interaction")));
        var first = platform.prompt;
        runtime.handleClick(viewer, first.submit(), "Crebs");
        runtime.handleClick(viewer, first.submit(), "Replay");
        assertEquals("Crebs", session.textValue(input));
        runtime.handleClick(viewer, session.registerClick(input, v -> fail("Expected text interaction")));
        assertEquals("Crebs", platform.prompt.value());
        runtime.handleClick(viewer, platform.prompt.cancel(), "Discard");
        assertEquals("Crebs", session.textValue(input));
        runtime.open(viewer, toggleMenu());
        assertEquals(List.of("open editor", "Crebs", "close editor", "editor -> test"), events);
        runtime.open(viewer, editor);
        assertEquals("Crebs", runtime.getSession(viewer).orElseThrow().textValue(input));
    }

    private CoreMenu toggleMenu() {
        return CoreMenu.builder("test").title("Test").theme(ThemeColour.LIGHT).rememberValues()
            .toggle("toggle").position(10, 10).add().build();
    }

    private record Viewer(UUID id) implements MenuViewer {
        public boolean online() { return true; }
        public Audience audience() { return Audience.empty(); }
        public <T> T unwrap(Class<T> type) { throw new UnsupportedOperationException(); }
    }

    private static final class FakePlatform implements MenuPlatform {
        private RenderedMenu frame;
        private TextPrompt prompt;
        public void showTextPrompt(MenuViewer viewer, TextPrompt prompt) { this.prompt = prompt; }
        private final List<Runnable> pending = new ArrayList<>();
        public void show(MenuViewer viewer, RenderedMenu menu) { frame = menu; }
        public void close(MenuViewer viewer) { frame = null; }
        public long tick(MenuViewer viewer) { return 0; }
        public void schedule(MenuViewer viewer, Runnable action, long delay) { pending.add(action); }
        public void requireThread() {}
        void flush() {
            var tasks = List.copyOf(pending);
            pending.clear();
            tasks.forEach(Runnable::run);
        }
    }
}
