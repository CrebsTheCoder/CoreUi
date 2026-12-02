package org.crebs.coreui.platform;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

public record TextPrompt(Component label, String value, int maxLength, Key submit, Key cancel) {
    public static final String INPUT_KEY = "value";
}
