# CoreUi

CoreUi is for making Ore UI-style menus in Minecraft. You build the menu in Java and CoreUi draws it with a resource pack. It works with Paper and Minestom.

Buttons, toggles, sliders, dropdowns and tabs are built in. You can use your own PNGs in menus, chat or action bars.

## What you need

- **Paper** 1.21.11 through 26.3, Java 21 or newer.
- **Minestom** 2026.10.07-26.2, Java 25. This one still needs more testing on a running server.

## How to open a menu

<img width="1333" height="872" alt="CoreUi menu example" src="https://github.com/user-attachments/assets/2924085e-00d4-43c9-b841-392f04737c4b" />

```java
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.crebs.coreui.CoreUi;
import org.crebs.coreui.menu.CoreMenu;
import org.crebs.coreui.menu.style.ThemeColour;

public void openSettings(Player player) {
    CoreUi coreUi = JavaPlugin.getPlugin(CoreUi.class);
    CoreMenu menu = CoreMenu.builder("myplugin-settings")
        .title("Settings")
        .header()
        .theme(ThemeColour.DARK)
        .rememberValues()
        .size(300, 180)
        .label("heading", "<gold>Your settings</gold>")
            .position(10, 12)
            .add()
        .toggle("notifications")
            .position(9, 30)
            .label("Notifications")
            .description("Receive server announcements")
            .initialValue(true)
            .onChange((p, enabled) -> p.sendMessage("Notifications: " + enabled))
            .add()
        .slider("volume")
            .position(9, 72)
            .label("Volume")
            .range(0, 100)
            .step(1)
            .initialValue(50)
            .onChange((p, value) -> p.sendMessage("Volume: " + value))
            .add()
        .button("reset")
            .compact()
            .position(9, 130)
            .label("Reset to defaults")
            .resetValues("notifications", "volume")
            .add()
        .build();
    coreUi.open(player, menu);
}
```

## Adding CoreUi to your plugin

Drop the CoreUi JAR in your server's `plugins` folder and add `depend: [CoreUi]` to your plugin's `plugin.yml`. Then add it as a compile-only dependency. Pick your build tool below.

### Gradle

Add this to your plugin's `build.gradle.kts`.

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("com.github.CrebsTheCoder.CoreUi:coreui-paper:dev-SNAPSHOT") {
        isTransitive = false
    }
}
```

Keep your Paper API dependency as well. Paper already provides the Adventure classes CoreUi uses.

### Maven

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.github.CrebsTheCoder.CoreUi</groupId>
        <artifactId>coreui-paper</artifactId>
        <version>dev-SNAPSHOT</version>
        <scope>provided</scope>
        <exclusions>
            <exclusion>
                <groupId>*</groupId>
                <artifactId>*</artifactId>
            </exclusion>
        </exclusions>
    </dependency>
</dependencies>
```

### Rows, columns and text inputs

```java
import org.crebs.coreui.menu.CoreMenu;
import org.crebs.coreui.menu.style.MenuTheme;
import org.crebs.coreui.menu.style.ThemeColour;

CoreMenu menu = CoreMenu.builder("profile")
    .title("Profile")
    .header()
    .menuTheme(new MenuTheme(ThemeColour.DARK, 0xFFFFFF, 0xB5B9B6))
    .rememberValues()
    .column(12, 6, group -> {
        group.label("heading", "Player profile").add();
        group.textInput("nickname").label("Nickname").maxLength(24)
            .onChange((viewer, value) -> viewer.sendMessage("Nickname saved"))
            .add();
    })
    .onOpen(viewer -> viewer.sendMessage("Profile opened"))
    .build();
```

Padding is the gap from the menu edge. Spacing goes between elements. Give each element in a row a width, since the default can take up all the room. Columns fill the width inside the padding. To start a row or column further down, pass `x, y` before padding and spacing. You can still use `position(x, y)` on an element to place it yourself.

Clicking the nickname field opens a Minecraft dialog. Save calls `onChange` if the text changed. `rememberValues()` keeps the nickname when the same player opens the menu again, up until a server restart.

### Custom elements and updates

For your own element, implement `CustomElement` and add it with `custom("id", YourElement::new)`. Use the properties the builder gives you. On the canvas, `(0, 0)` is the top left of your element. `canvas.onClick(...)` makes the whole element clickable. If you only want to change the text colors, use `MenuTheme` with either built-in skin.

Call `updateElement(player, replacement)` on Paper or Minestom to swap an element for one player. Keep its id, type and page the same. If the player can see it, CoreUi resends the dialog and keeps their current page and other control values. Use `session.element("id")` to get the element they're using.

When you open another menu, the old one gets `onClose` and then `onSwitch`. After that the new one gets `onOpen`. `onClose` also runs if you call `close`, the player uses the close button or disconnects, or the session expires. Escape can dismiss the main dialog on the client and CoreUi only finds out when the session expires or closes another way.

### Menu callbacks

On Paper, open a menu with `coreUi.open(player, menu)`. Callbacks receive a `MenuViewer`, so you can use the same menu on either platform. If you need the actual player object, unwrap it like this.

```java
builder.button("example")
    .position(10, 10)
    .onClick(viewer -> {
        viewer.sendMessage("Clicked!");
        Player player = viewer.unwrap(Player.class);
        player.setFoodLevel(20);
    })
    .add();
```

Here, `Player` is Bukkit's player class. Use Minestom's class in a Minestom application. If you're updating an older CoreUi menu, callbacks that explicitly used Bukkit `Player` will need this change.

On Paper, do menu stuff on the main server thread. That includes reading or changing a session. Folia isn't supported yet.

### Minestom

Add `com.github.CrebsTheCoder.CoreUi:coreui-minestom:<version>` as an `implementation` dependency alongside Minestom. After initializing your server, create one CoreUi instance:

```java
import org.crebs.coreui.minestom.MinestomCoreUi;
import org.crebs.coreui.minestom.MinestomViewer;

MinestomCoreUi ui = new MinestomCoreUi();
ui.open(player, menu);
ui.execute(runtime -> runtime.navigate(new MinestomViewer(player), "settings"));
```

`open()` returns a future that completes once the menu operation has run. Call `ui.close()` before stopping your server to remove the listeners and close active menus. Menu callbacks run on the global scheduler; if a callback changes player or world state, schedule that work on the appropriate entity or instance scheduler.

For the resource pack, create a `GlyphManager` with `new GlyphManager(dataDirectory, packAssetsJar, outputDirectory)` and call `reload()`. Pass the CoreUi pack JAR, or your shaded JAR containing `resource-pack/`, as `packAssetsJar`. Once generation finishes, you can look up glyphs and send players your hosted pack. Hosting and sending the pack are handled by your application.

## Where's the resource pack?

On Paper, look for `plugins/CoreUi/Pack/CoreUi.zip` after the plugin starts. It builds in the background. Run `/coreui reload` to reload your glyphs and rebuild it. The command needs `coreui.reload`, which operators have by default, and also works from the console.

To put the ZIP somewhere else, edit `plugins/CoreUi/config.yml`.

```yaml
pack:
  output-directory: Pack
```

Paths in the config are relative to `plugins/CoreUi`, or you can use an absolute path. For example, `../SharedPacks/CoreUi` saves the ZIP at `plugins/SharedPacks/CoreUi/CoreUi.zip`. Run `/coreui reload` after changing it. Your source images still go in `plugins/CoreUi/Glyphs`.

From your plugin, you can also choose a folder for one rebuild:

```java
coreUi.reloadPack(Path.of("plugins", "SharedPacks", "CoreUi"));
```

`reloadPack(Path)` leaves the configured default alone. Unlike the config setting, relative paths passed to the Java API start at the server working directory. If you use `GlyphManager` directly, you can set the default folder through its constructor or `setOutputDirectory(Path)`.

Using Oraxen, ItemsAdder or another pack manager? Merge `CoreUi.zip` into your pack through that manager's workflow. Include the fonts, textures, shader overlays and their metadata. If both packs change the same Minecraft shader, those changes need to be combined.

The ZIP includes overlays for `1.21.11`, `26.1.x`, `26.2.x` and `26.3`, so Minecraft can select the right shaders from one pack. Check the result in-game on the versions you plan to support.

## Custom glyphs

1. Add a PNG to `plugins/CoreUi/Glyphs`, such as `heart.png` or `icons/coin.png`.
2. Run `/coreui reload` and wait for the rebuild to finish.
3. Update your hosted resource pack and have players load it.

The file path without the extension is the glyph ID. `heart.png` is `heart`, and `icons/coin.png` is `icons/coin`. Use lowercase letters, numbers, underscores and hyphens for names. Adding or removing another image won't change an existing glyph's ID.

If a glyph is too big or sits too high, add it to `plugins/CoreUi/glyphs.yml`. Width scales with the height. If you leave these settings out, both values default to the image's height.

```yaml
glyphs:
  heart:
    height: 16
    ascent: 12
```

Height must be between `1` and `256`. Ascent must be between `-256` and the configured height.

Once the pack has finished generating, get the glyph by its ID:

```java
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.crebs.coreui.CoreUi;
import org.crebs.coreui.glyph.Glyph;

public void showHeart(Player player) {
    CoreUi coreUi = JavaPlugin.getPlugin(CoreUi.class);
    if (!coreUi.getGlyphs().all().containsKey("heart")) return;
    Glyph heart = coreUi.getGlyphs().get("heart");
    player.sendMessage(Component.text("Health: ").append(heart.component()));
    player.sendActionBar(heart.component());
}
```

To put the same glyph in a menu:

```java
builder.glyph("health-icon", heart)
    .position(20, 40)
    .add();
```

The position is the glyph's top-left corner. Its size comes from the glyph settings.

You can get all loaded glyphs with `coreUi.getGlyphs().all()`. `reloadPack()` returns a `CompletableFuture<Path>`, so wait for it to finish before using newly added images. If a rebuild fails, CoreUi keeps the previous pack and glyphs.

After changing a glyph's dimensions, look it up again and rebuild any menus using it. Reload callbacks run asynchronously, so schedule menu updates back onto the server thread.

Use `.glyph(...)` for menu images. Labels are measured using the built-in font, and custom images inside dropdown overlay text aren't supported yet.

## Text colours

You can use MiniMessage in titles, headers, labels, descriptions and indicator labels:

```java
builder.label("heading", "<gold>Health</gold> <green>100</green>")
    .position(10, 12)
    .add();
```

These methods also accept Adventure components. Use `Component.text(...)` when you want literal text rather than MiniMessage formatting.

Leave the colour out to use the theme default. Animated dropdown overlay text still uses the theme palette.

## Building from source

Look in `coreui-api` for the menu types, `coreui-core` for rendering and sessions, and `coreui-pack` for pack generation. Paper and Minestom share those modules and have their own code for dialogs, clicks and scheduling.

To build the project, use Java 25 and run `./gradlew build`. The Paper JAR will be in `coreui-paper/build/libs/CoreUi-<version>.jar`. You can also use `./gradlew runServer` to start the Paper test server. The dependency examples use `dev-SNAPSHOT`, which follows the pushed development branch. Use a release tag when you want a fixed version.

## Credits

CoreUi builds its resource pack with [Packer](https://github.com/DRAGNIL68/Packer) by DRAGNIL68.
