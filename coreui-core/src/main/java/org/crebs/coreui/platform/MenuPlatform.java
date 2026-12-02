package org.crebs.coreui.platform;

public interface MenuPlatform {
    void show(MenuViewer viewer, RenderedMenu menu);
    default void showTextPrompt(MenuViewer viewer, TextPrompt prompt) {
        throw new UnsupportedOperationException("This menu platform does not support text prompts");
    }

    void close(MenuViewer viewer);
    void schedule(MenuViewer viewer, Runnable action, long delayTicks);
    long tick(MenuViewer viewer);
    void requireThread();
}
