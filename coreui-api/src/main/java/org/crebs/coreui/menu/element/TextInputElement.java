package org.crebs.coreui.menu.element;

import org.crebs.coreui.platform.MenuViewer;
import java.util.Objects;
import java.util.function.BiConsumer;

public record TextInputElement(ElementProperties properties, String initialValue, int maxLength,
                               BiConsumer<MenuViewer, String> onChange) implements MenuElement {
    public TextInputElement {
        Objects.requireNonNull(properties);
        Objects.requireNonNull(initialValue);
        Objects.requireNonNull(onChange);
        Bounds bounds = properties.bounds();
        if (bounds.height() != 33 || bounds.width() < 60) {
            throw new IllegalArgumentException("Text input rows require a height of 33 and width of at least 60");
        }
        if (maxLength < 1 || maxLength > 1024 || initialValue.length() > maxLength
                || initialValue.contains("\n") || initialValue.contains("\r")) {
            throw new IllegalArgumentException("Text input requires a single line within its 1..1024 character limit");
        }
    }

    public boolean accepts(String text) {
        return text != null && text.length() <= maxLength && !text.contains("\n") && !text.contains("\r");
    }
}
