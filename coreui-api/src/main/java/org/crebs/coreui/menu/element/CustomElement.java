package org.crebs.coreui.menu.element;

import net.kyori.adventure.text.Component;
import org.crebs.coreui.glyph.Glyph;
import org.crebs.coreui.platform.MenuViewer;
import java.util.function.Consumer;

/** canvas coords start at the top left of this element */
public interface CustomElement extends MenuElement {
    void render(Canvas canvas);

    interface Canvas {
        void text(int x, int y, Component text);
        void glyph(int x, int y, Glyph glyph);
        boolean focused();
        boolean pressed();
        void onClick(Consumer<MenuViewer> action);
    }
}
