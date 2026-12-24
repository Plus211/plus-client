# Plus Client

Fabric 1.21.11 client with a neon-purple ClickGUI (Mojang mappings, Java 21).

- Open GUI: **Right Shift** in game, or the **Plus Client** button in the pause menu (for phones).
- Every module can have a **keybind** (select a module, tap Bind, press a key; Delete clears it).
- Settings, keybinds and the last selected tab/module are saved to `config/plusclient.properties` (atomic write + `.bak`).
- Each module has a **Reset to default** button in its settings panel.
- Build: push to `main`, GitHub Actions builds `plus-client-<major>.<minor>.<run>.jar` and publishes it as a Release.

## Architecture notes (v6)
- `Module.onWorldChange()` is called for every module when the world / dimension / player object changes (respawn, rejoin).
- `Slots` arbitrates the hotbar: modules that hold a slot across ticks `lock()` it; other hotbar-switching modules yield.
- `Dmg` estimates explosion damage (crystal power 6, anchor power 5) for target and self; `Dbg` throttles debug output.
- No raw GLFW polling anywhere (CI fails the build if it appears). Input = `KeyboardHandlerMixin` + Screen events.
