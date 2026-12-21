# Plus Client

Fabric 1.21.11 client with a neon-purple ClickGUI (Mojang mappings, Java 21).

- Open GUI: **Right Shift** in game, or the **Plus Client** button in the pause menu (for phones).
- Every module can have a **keybind** (select a module, tap Bind, press a key; Delete clears it).
- Settings, keybinds and the last selected tab/module are saved to `config/plusclient.properties`.
- Build: push to `main`, GitHub Actions builds `plus-client-<major>.<minor>.<run>.jar` and publishes it as a Release.
- Put the jar in `mods/` next to Fabric API.

## Input system (v5)
No raw GLFW polling anywhere (Zalith/Android GLFW emulation throws IndexOutOfBounds for some keys).
- In game: `KeyboardHandlerMixin` -> `InputManager` (RShift, module keybinds, press-only, ignores key repeat).
- In the GUI: Minecraft screen events (`mouseClicked/Released/Dragged/Scrolled`, `keyPressed`, `charTyped`).
- CI fails the build if `glfwGetKey` / `glfwGetMouseButton` / `glfwGetCurrentContext` appear in `src/main/java`.
