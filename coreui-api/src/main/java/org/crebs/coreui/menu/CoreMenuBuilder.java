package org.crebs.coreui.menu;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.crebs.coreui.platform.MenuViewer;
import org.crebs.coreui.menu.element.*;
import org.crebs.coreui.menu.style.ThemeColour;
import org.crebs.coreui.menu.style.MenuTheme;
import org.crebs.coreui.menu.style.ButtonStyle;
import java.util.*;
import java.util.function.*;

public final class CoreMenuBuilder {
    private final String id;
    private Component title;
    private boolean headerEnabled;
    private Component header;
    private String defaultPage = "main";
    private MenuTheme theme;
    private Consumer<MenuViewer> onOpen = viewer -> {};
    private Consumer<MenuViewer> onClose = viewer -> {};
    private CoreMenu.SwitchListener onSwitch = (viewer, previous, next) -> {};
    private Layout layout;
    private int width = 300;
    private int height = 240;
    private boolean rememberValues;
    private final List<MenuElement> elements = new ArrayList<>();
    private final Set<String> elementIds = new HashSet<>();

    public CoreMenuBuilder(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Menu id isn't set");
        }
        this.id = id;
    }

    public GlyphBuilder glyph(String id, org.crebs.coreui.glyph.Glyph glyph) {
        return new GlyphBuilder(id, glyph);
    }

    public final class GlyphBuilder extends ElementBuilder<GlyphBuilder> {
        private final org.crebs.coreui.glyph.Glyph glyph;

        private GlyphBuilder(String id, org.crebs.coreui.glyph.Glyph glyph) {
            super(id);
            this.glyph = Objects.requireNonNull(glyph);
            width = Math.max(1, glyph.width());
            height = glyph.height();
        }

        protected GlyphBuilder self() { return this; }
        protected MenuElement create() { return new GlyphElement(properties(), glyph); }
    }

    public CoreMenuBuilder title(Component value) {
        title = Objects.requireNonNull(value);
        return this;
    }

    public CoreMenuBuilder title(String value) {
        return title(MiniMessage.miniMessage().deserialize(value));
    }

    public CoreMenuBuilder theme(ThemeColour value) {
        return menuTheme(MenuTheme.of(value));
    }

    public CoreMenuBuilder menuTheme(MenuTheme value) {
        theme = Objects.requireNonNull(value);
        return this;
    }

    public CoreMenuBuilder onOpen(Consumer<MenuViewer> action) {
        onOpen = Objects.requireNonNull(action);
        return this;
    }

    public CoreMenuBuilder onClose(Consumer<MenuViewer> action) {
        onClose = Objects.requireNonNull(action);
        return this;
    }

    /** runs on the old menu when you open another one for the same player */
    public CoreMenuBuilder onSwitch(CoreMenu.SwitchListener action) {
        onSwitch = Objects.requireNonNull(action);
        return this;
    }

    /**
     * adds elements left to right. Give each one a width or the first one can take up the whole row.
     * @param padding gap from the edge of the menu
     * @param spacing gap between elements
     * @param children add your elements here with add()
     */
    public CoreMenuBuilder row(int padding, int spacing, Consumer<CoreMenuBuilder> children) {
        return row(0, 0, padding, spacing, children);
    }

    public CoreMenuBuilder row(int x, int y, int padding, int spacing, Consumer<CoreMenuBuilder> children) {
        return layout(true, x, y, padding, spacing, children);
    }

    /** stacks elements from top to bottom. The default width fills the space inside the padding. */
    public CoreMenuBuilder column(int padding, int spacing, Consumer<CoreMenuBuilder> children) {
        return column(0, 0, padding, spacing, children);
    }

    public CoreMenuBuilder column(int x, int y, int padding, int spacing, Consumer<CoreMenuBuilder> children) {
        return layout(false, x, y, padding, spacing, children);
    }

    private CoreMenuBuilder layout(boolean horizontal, int x, int y, int padding, int spacing, Consumer<CoreMenuBuilder> children) {
        if (layout != null) throw new IllegalStateException("Layout groups cannot be nested");
        if (x < 0 || y < 0 || padding < 0 || spacing < 0
                || x + 2L * padding >= width || y + 2L * padding >= height) {
            throw new IllegalArgumentException("Invalid layout origin (" + x + ", " + y + "), padding "
                    + padding + " or spacing " + spacing + " in menu '" + id + "'");
        }
        layout = new Layout(horizontal, x + padding, y + padding, padding, spacing);
        int start = elements.size();
        try {
            children.accept(this);
        } catch (RuntimeException | Error exception) {
            for (MenuElement element : elements.subList(start, elements.size())) elementIds.remove(element.id());
            elements.subList(start, elements.size()).clear();
            throw exception;
        } finally {
            layout = null;
        }
        return this;
    }

    private static final class Layout {
        private final boolean horizontal;
        private final int left;
        private final int top;
        private final int padding;
        private final int spacing;
        private long next;

        private Layout(boolean horizontal, int left, int top, int padding, int spacing) {
            this.horizontal = horizontal;
            this.left = left;
            this.top = top;
            this.padding = padding;
            this.spacing = spacing;
            next = horizontal ? left : top;
        }
    }

    public CoreMenuBuilder header() {
        headerEnabled = true;
        return this;
    }

    public CoreMenuBuilder header(Component value) {
        headerEnabled = true;
        header = Objects.requireNonNull(value);
        return this;
    }

    public CoreMenuBuilder header(String value) {
        return header(MiniMessage.miniMessage().deserialize(value));
    }

    /** keeps control values per player and menu id until the server restarts */
    public CoreMenuBuilder rememberValues() {
        rememberValues = true;
        return this;
    }

    public CoreMenuBuilder defaultPage(String value) {
        if (value == null || value.isBlank() || value.equals("*")) {
            throw new IllegalArgumentException("Invalid default page");
        }
        defaultPage = value;
        return this;
    }

    public CoreMenuBuilder size(int width, int height) {
        if (width < 140 || width > 480 || height < 90 || height > 320) {
            throw new IllegalArgumentException("Menu '" + id + "' is " + width + "x" + height
                    + "; width must be 140..480 and height must be 90..320");
        }
        this.width = width;
        this.height = height;
        return this;
    }

    public CoreMenuBuilder addElement(MenuElement element) {
        Objects.requireNonNull(element);
        if (!elementIds.add(element.id())) {
            throw new IllegalArgumentException("Duplicate element id: " + element.id());
        }
        elements.add(element);
        return this;
    }

    public CustomBuilder custom(String id, Function<ElementProperties, CustomElement> factory) {
        return new CustomBuilder(id, factory);
    }

    public final class CustomBuilder extends ElementBuilder<CustomBuilder> {
        private final Function<ElementProperties, CustomElement> factory;

        private CustomBuilder(String id, Function<ElementProperties, CustomElement> factory) {
            super(id);
            this.factory = Objects.requireNonNull(factory);
        }

        protected CustomBuilder self() { return this; }

        protected MenuElement create() {
            ElementProperties properties = properties();
            CustomElement element = Objects.requireNonNull(factory.apply(properties));
            if (!properties.equals(element.properties())) {
                throw new IllegalArgumentException("Custom element must use the properties supplied by its builder");
            }
            return element;
        }
    }

    public LabelBuilder label(String id, Component text) {
        return new LabelBuilder(id).label(text);
    }

    public LabelBuilder label(String id, String text) {
        return label(id, MiniMessage.miniMessage().deserialize(text));
    }

    public ButtonBuilder button(String id) {
        return new ButtonBuilder(id);
    }

    /** opens a Minecraft text dialog when clicked. onChange runs when the player saves a different value. */
    public TextInputBuilder textInput(String id) { return new TextInputBuilder(id); }

    public final class TextInputBuilder extends ElementBuilder<TextInputBuilder> {
        private String initial = "";
        private int maxLength = 64;
        private BiConsumer<MenuViewer, String> onChange = (viewer, value) -> {};

        private TextInputBuilder(String id) { super(id); }
        public TextInputBuilder initialValue(String value) { initial = Objects.requireNonNull(value); return this; }
        public TextInputBuilder maxLength(int value) { maxLength = value; return this; }
        public TextInputBuilder onChange(BiConsumer<MenuViewer, String> action) {
            onChange = Objects.requireNonNull(action);
            return this;
        }
        protected TextInputBuilder self() { return this; }
        protected MenuElement create() { return new TextInputElement(properties(), initial, maxLength, onChange); }
    }

    public ToggleBuilder toggle(String id) {
        return new ToggleBuilder(id);
    }

    public SliderBuilder slider(String id) {
        return new SliderBuilder(id);
    }

    public DropdownBuilder dropdown(String id) {
        return new DropdownBuilder(id);
    }

    public PanelBuilder panel(String id) {
        return new PanelBuilder(id);
    }

    public ButtonBuilder tab(String id, String targetPage) {
        return button(id).compact().style(ButtonStyle.TAB).targetPage(targetPage);
    }

    public ToggleBuilder checkbox(String id) { return toggle(id).checkbox(); }
    public DisplayBuilder badge(String id) { return new DisplayBuilder(id, DisplayElement.Kind.BADGE).size(90, 18); }
    public DisplayBuilder progress(String id) { return new DisplayBuilder(id, DisplayElement.Kind.PROGRESS).size(200, 30); }
    public DisplayBuilder divider(String id) { return new DisplayBuilder(id, DisplayElement.Kind.DIVIDER).size(width - 20, 1); }

    public CoreMenu build() {
        if (title == null) {
            throw new IllegalStateException("Menu title isn't set");
        }
        if (theme == null) {
            throw new IllegalStateException("Theme isn't set");
        }
        if (elements.stream().noneMatch(e -> e.page().equals(defaultPage))) {
            throw new IllegalStateException("Default page has no elements");
        }
        for (MenuElement element : elements) {
            try {
                CoreMenu.validatePlacement(id, width, height, element);
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException(exception.getMessage(), exception);
            }
            if (element instanceof ButtonElement button && button.targetPage() != null
                    && elements.stream().noneMatch(e -> e.page().equals(button.targetPage()))) {
                throw new IllegalStateException("Unknown target page: " + button.targetPage());
            }
            if (element instanceof ButtonElement button) {
                for (String target : button.resetValues()) {
                    MenuElement control = elements.stream().filter(e -> e.id().equals(target)).findFirst()
                            .orElseThrow(() -> new IllegalStateException("Unknown reset control: " + target));
                    if (!(control instanceof ToggleElement || control instanceof SliderElement || control instanceof DropdownElement)) {
                        throw new IllegalStateException("Reset target has no value: " + target);
                    }
                }
            }
        }
        Component visibleHeader = headerEnabled ? Objects.requireNonNullElse(header, title) : null;
        return new CoreMenu(id, title, visibleHeader,
                defaultPage, theme, width, height, rememberValues, elements, new MenuLifecycle(onOpen, onClose, onSwitch));
    }

    public abstract class ElementBuilder<B extends ElementBuilder<B>> {
        protected final String id;
        protected int x;
        protected int y;
        protected int width = -1;
        protected int height = 33;
        protected String page = defaultPage;
        protected Component label = Component.empty();
        protected Component description = Component.empty();
        private boolean added;
        private boolean positioned;

        protected ElementBuilder(String id) {
            this.id = id;
        }

        protected abstract B self();

        protected abstract MenuElement create();

        /** pixels from the top left of the menu body, below the header if you added one */
        public B position(int x, int y) {
            if (x < 0 || y < 0) {
                throw new IllegalArgumentException("Element '" + id + "' has negative position (" + x + ", " + y + ")");
            }
            positioned = true;
            this.x = x;
            this.y = y;
            return self();
        }

        public B size(int width, int height) {
            if (width < 1 || height < 1) {
                throw new IllegalArgumentException("Element '" + id + "' needs a positive size, got " + width + "x" + height);
            }
            this.width = width;
            this.height = height;
            return self();
        }

        public B page(String page) {
            this.page = page;
            return self();
        }

        public B label(Component value) {
            label = Objects.requireNonNull(value);
            return self();
        }

        public B label(String value) {
            return label(MiniMessage.miniMessage().deserialize(value));
        }

        public B description(Component value) {
            description = Objects.requireNonNull(value);
            return self();
        }

        public B description(String value) {
            return description(MiniMessage.miniMessage().deserialize(value));
        }

        protected int resolvedWidth() {
            if (width >= 0) {
                return width;
            }
            return Math.max(60, CoreMenuBuilder.this.width - 2 * x - 2);
        }

        protected int resolvedHeight() {
            return height;
        }

        protected ElementProperties properties() {
            return new ElementProperties(id, new Bounds(x, y, resolvedWidth(), resolvedHeight()), page, label, description);
        }

        public CoreMenuBuilder add() {
            if (added) {
                throw new IllegalStateException("Element already added: " + id);
            }
            // if you set a position yourself, leave it there
            Layout group = positioned ? null : layout;
            if (group != null) {
                int available = group.horizontal ? CoreMenuBuilder.this.width : CoreMenuBuilder.this.height;
                if (group.next >= available - group.padding) {
                    throw new IllegalArgumentException("Layout has no room for element '" + id + "'");
                }
                x = group.horizontal ? (int) group.next : group.left;
                y = group.horizontal ? group.top : (int) group.next;
                if (width < 0) width = Math.min(470, CoreMenuBuilder.this.width - x - group.padding);
                if (height < 0) height = CoreMenuBuilder.this.height - y - group.padding;
            }
            MenuElement element;
            try {
                element = create();
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Invalid element '" + id + "': " + exception.getMessage(), exception);
            }
            if (group != null) {
                Bounds bounds = element.bounds();
                if ((long) x + bounds.width() > CoreMenuBuilder.this.width - group.padding
                        || (long) y + bounds.height() > CoreMenuBuilder.this.height - group.padding) {
                    throw new IllegalArgumentException("Element '" + id + "' at " + bounds + " exceeds layout padding " + group.padding);
                }
                group.next += (group.horizontal ? bounds.width() : bounds.height()) + (long) group.spacing;
            }
            addElement(element);
            added = true;
            return CoreMenuBuilder.this;
        }
    }

    public final class LabelBuilder extends ElementBuilder<LabelBuilder> {
        private LabelBuilder(String id) {
            super(id);
            height = 9;
        }

        protected LabelBuilder self() {
            return this;
        }

        protected MenuElement create() {
            return new LabelElement(properties());
        }
    }

    public final class PanelBuilder extends ElementBuilder<PanelBuilder> {
        private PanelBuilder(String id) {
            super(id);
            height = -1;
        }

        protected PanelBuilder self() {
            return this;
        }

        @Override
        protected int resolvedWidth() {
            if (width >= 0) {
                return width;
            }
            return Math.max(8, CoreMenuBuilder.this.width - 2 * x);
        }

        @Override
        protected int resolvedHeight() {
            if (height >= 0) {
                return height;
            }
            return Math.max(8, CoreMenuBuilder.this.height - 2 * y);
        }

        protected MenuElement create() {
            return new PanelElement(properties());
        }
    }

    public final class ButtonBuilder extends ElementBuilder<ButtonBuilder> {
        private ButtonStyle style = ButtonStyle.DEFAULT;
        private boolean selected;
        public ButtonBuilder selected(boolean value) { selected = value; return this; }
        private boolean enabled = true;
        public ButtonBuilder style(ButtonStyle value) { style = Objects.requireNonNull(value); return this; }
        public ButtonBuilder disabled() { enabled = false; return this; }
        private String targetPage;
        private List<String> resetValues = List.of();
        private Consumer<MenuViewer> onClick = player -> {
        };

        private ButtonBuilder(String id) {
            super(id);
        }

        protected ButtonBuilder self() {
            return this;
        }

        public ButtonBuilder compact() {
            return size(110, 24);
        }

        public ButtonBuilder targetPage(String value) {
            targetPage = Objects.requireNonNull(value);
            return this;
        }

        public ButtonBuilder onClick(Consumer<MenuViewer> value) {
            onClick = Objects.requireNonNull(value);
            return this;
        }

        public ButtonBuilder resetValues(String... ids) {
            resetValues = List.of(ids);
            return this;
        }

        protected MenuElement create() {
            return new ButtonElement(properties(), targetPage, resetValues, onClick, style, enabled, selected);
        }
    }

    public final class ToggleBuilder extends ElementBuilder<ToggleBuilder> {
        private boolean checkbox;
        private Component indicatorLabel = Component.empty();
        public ToggleBuilder indicatorLabel(Component value) { indicatorLabel = Objects.requireNonNull(value); return this; }
        public ToggleBuilder indicatorLabel(String value) { return indicatorLabel(MiniMessage.miniMessage().deserialize(value)); }
        private boolean enabled = true;
        public ToggleBuilder checkbox() { checkbox = true; return this; }
        public ToggleBuilder disabled() { enabled = false; return this; }
        private boolean initialValue;
        private BiConsumer<MenuViewer, Boolean> onChange = (player, value) -> {
        };

        private ToggleBuilder(String id) {
            super(id);
        }

        protected ToggleBuilder self() {
            return this;
        }

        public ToggleBuilder initialValue(boolean value) {
            initialValue = value;
            return this;
        }

        public ToggleBuilder onChange(BiConsumer<MenuViewer, Boolean> value) {
            onChange = Objects.requireNonNull(value);
            return this;
        }

        protected MenuElement create() {
            return new ToggleElement(properties(), initialValue, onChange, checkbox, enabled, indicatorLabel);
        }
    }

    public final class DisplayBuilder extends ElementBuilder<DisplayBuilder> {
        private final DisplayElement.Kind kind;
        private double progress;
        private DisplayBuilder(String id, DisplayElement.Kind kind) { super(id); this.kind = kind; }
        public DisplayBuilder value(double value) { progress = value; return this; }
        protected DisplayBuilder self() { return this; }
        protected MenuElement create() { return new DisplayElement(properties(), kind, progress); }
    }

    public final class SliderBuilder extends ElementBuilder<SliderBuilder> {
        private boolean enabled = true;
        public SliderBuilder disabled() { enabled = false; return this; }
        private int min = 0;
        private int max = 100;
        private int step = 5;
        private int initialValue = 0;
        private BiConsumer<MenuViewer, Integer> onChange = (player, value) -> {
        };

        private SliderBuilder(String id) {
            super(id);
        }

        protected SliderBuilder self() {
            return this;
        }

        public SliderBuilder range(int min, int max) {
            this.min = min;
            this.max = max;
            return this;
        }

        public SliderBuilder step(int value) {
            step = value;
            return this;
        }

        public SliderBuilder initialValue(int value) {
            initialValue = value;
            return this;
        }

        public SliderBuilder onChange(BiConsumer<MenuViewer, Integer> value) {
            onChange = Objects.requireNonNull(value);
            return this;
        }

        protected MenuElement create() {
            return new SliderElement(properties(), min, max, step, initialValue, onChange, enabled);
        }
    }

    public final class DropdownBuilder extends ElementBuilder<DropdownBuilder> {
        private List<Component> options = List.of();
        private int initialValue;
        private BiConsumer<MenuViewer, Integer> onChange = (player, value) -> {
        };

        private DropdownBuilder(String id) {
            super(id);
        }

        protected DropdownBuilder self() {
            return this;
        }

        public DropdownBuilder options(Component... values) {
            options = List.of(values);
            return this;
        }

        public DropdownBuilder initialValue(int value) {
            initialValue = value;
            return this;
        }

        public DropdownBuilder onChange(BiConsumer<MenuViewer, Integer> value) {
            onChange = Objects.requireNonNull(value);
            return this;
        }

        protected MenuElement create() {
            return new DropdownElement(properties(), options, initialValue, onChange);
        }
    }
}
