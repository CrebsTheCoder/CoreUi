package org.crebs.coreui.menu;

import org.crebs.coreui.platform.MenuViewer;
import java.util.function.Consumer;

record MenuLifecycle(Consumer<MenuViewer> open, Consumer<MenuViewer> close,
                     CoreMenu.SwitchListener switchMenu) {}
