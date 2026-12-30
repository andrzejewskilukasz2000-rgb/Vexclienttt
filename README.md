# Vex Client

Vex Client is a custom Windows launcher and optional Fabric client mod for Minecraft Java Edition.

## Windows launcher

- .NET 8 / WPF desktop application
- Self-contained Windows x64 executable
- Custom purple interface
- Minecraft version selection and launch flow
- Microsoft account sign-in
- Settings and optimization
- Modrinth mod discovery and installation

Build: [Windows launcher workflow](.github/workflows/build-launcher.yml)

## Vex Fabric mod

The separate Vex Fabric mod adds the in-game Vex features for Minecraft 1.21.11:

- Purple Vex branding on the Minecraft title screen
- Vex ClickGUI with HUD, FPS, ping and coordinates toggles
- Configurable HUD module settings saved to the local config
- Zoom keybinding

Requirements: Java 21, Minecraft 1.21.11 and Fabric Loader.

Build: [Vex mod workflow](.github/workflows/build-vex-mod.yml)

The mod JAR and Windows launcher EXE are separate outputs. The launcher can install the Vex Fabric profile, while the mod supplies the in-game Vex features.
