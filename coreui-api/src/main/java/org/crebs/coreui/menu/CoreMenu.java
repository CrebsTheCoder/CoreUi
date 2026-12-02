package org.crebs.coreui.menu;

import net.kyori.adventure.text.Component;
import org.crebs.coreui.menu.style.ThemeColour;
import org.crebs.coreui.menu.element.DropdownElement;
import org.crebs.coreui.menu.element.MenuElement;
import java.util.List;
import org.crebs.coreui.menu.style.MenuTheme;
import org.crebs.coreui.platform.MenuViewer;

public final class CoreMenu {
    private final String id;
    private final Component title;
    private final Component header;
    private final String defaultPage;
    private final MenuTheme theme;
    private final MenuLifecycle lifecycle;
    private final int width;
    private final int height;
    private final boolean rememberValues;
    private final List<MenuElement> elements;

    CoreMenu(String id, Component title, Component header, String defaultPage, MenuTheme theme,
             int width, int height, boolean rememberValues, List<MenuElement> elements, MenuLifecycle lifecycle) {
        this.id = id;
        this.title = title;
        this.header = header;
        this.defaultPage = defaultPage;
        this.theme = theme;
        this.lifecycle = lifecycle;
        this.width = width;
        this.height = height;
        this.rememberValues = rememberValues;
        this.elements = List.copyOf(elements);
    }

    public void validatePlacement(MenuElement element) {
        validatePlacement(id, width, height, element);
    }

    static void validatePlacement(String id, int width, int height, MenuElement element) {
        var bounds = element.bounds();
        long bottom = (long) bounds.y() + bounds.height();
        if (element instanceof DropdownElement dropdown) {
            bottom = (long) bounds.y() + 36 + dropdown.options().size() * 24;
        }
        if ((long) bounds.x() + bounds.width() > width || bottom > height) {
            throw new IllegalArgumentException("Element '" + element.id() + "' at " + bounds
                    + " needs bottom edge " + bottom + " in menu '" + id + "' (" + width + "x" + height + ")");
        }
    }

    public static CoreMenuBuilder builder(String id) {
        return new CoreMenuBuilder(id);
    }

    public String getId() {
        return id;
    }

    public Component getTitle() {
        return title;
    }

    public Component getHeader() { return header; }

    public boolean hasHeader() { return header != null; }

    public String getDefaultPage() {
        return defaultPage;
    }

    public ThemeColour getTheme() {
        return theme.skin();
    }

    public MenuTheme getMenuTheme() { return theme; }

    public void opened(MenuViewer viewer) { lifecycle.open().accept(viewer); }
    public void closed(MenuViewer viewer) { lifecycle.close().accept(viewer); }
    public void switched(MenuViewer viewer, CoreMenu next) { lifecycle.switchMenu().accept(viewer, this, next); }

    @FunctionalInterface
    public interface SwitchListener {
        void accept(MenuViewer viewer, CoreMenu previous, CoreMenu next);
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean remembersValues() {
        return rememberValues;
    }

    public List<MenuElement> getElements() {
        return elements;
    }
}
