using System.IO;
using System.Text.Json;

namespace VexClient.Launcher;

public sealed class LauncherSettings
{
    public string GameDirectory { get; set; } = string.Empty;
    public string SelectedVersion { get; set; } = "1.21.11";
    public string FabricInstalledFor { get; set; } = string.Empty;
    public int RamMb { get; set; } = 4096;
    public string OptimizationProfile { get; set; } = "Balanced";
    public bool StartLauncherFullscreen { get; set; }

    private static string SettingsPath => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "VexClient",
        "launcher-settings.json");

    public static LauncherSettings Load()
    {
        try
        {
            if (!File.Exists(SettingsPath))
                return new LauncherSettings();

            return JsonSerializer.Deserialize<LauncherSettings>(
                File.ReadAllText(SettingsPath)) ?? new LauncherSettings();
        }
        catch
        {
            return new LauncherSettings();
        }
    }

    public void Save()
    {
        var directory = Path.GetDirectoryName(SettingsPath)!;
        Directory.CreateDirectory(directory);
        var json = JsonSerializer.Serialize(this, new JsonSerializerOptions
        {
            WriteIndented = true
        });
        File.WriteAllText(SettingsPath, json);
    }
}
