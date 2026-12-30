using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using Microsoft.Win32;

namespace VexClient.Launcher;

public partial class MainWindow : Window
{
    private const string VersionManifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private const string VexModpackVersion = "1.21.11";
    private static readonly HttpClient Http = new();
    private readonly LauncherSettings _settings = LauncherSettings.Load();
    private bool _loadingVersions;

    public MainWindow()
    {
        InitializeComponent();

        if (string.IsNullOrWhiteSpace(_settings.GameDirectory))
            _settings.GameDirectory = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
                ".minecraft");

        RefreshGameDirectory();
        Loaded += async (_, _) => await LoadGameVersionsAsync();
    }

    private async Task LoadGameVersionsAsync()
    {
        _loadingVersions = true;
        VersionComboBox.IsEnabled = false;
        VersionStatusText.Text = "Loading official release list from Mojang...";

        try
        {
            using var response = await Http.GetAsync(VersionManifestUrl);
            response.EnsureSuccessStatusCode();

            await using var stream = await response.Content.ReadAsStreamAsync();
            using var document = await JsonDocument.ParseAsync(stream);

            var releases = document.RootElement
                .GetProperty("versions")
                .EnumerateArray()
                .Where(item => item.GetProperty("type").GetString() == "release")
                .Select(item => item.GetProperty("id").GetString())
                .Where(id => !string.IsNullOrWhiteSpace(id))
                .Cast<string>()
                .ToList();

            VersionComboBox.ItemsSource = releases;

            var savedVersion = _settings.SelectedVersion;
            var selected = releases.Contains(savedVersion)
                ? savedVersion
                : releases.Contains(VexModpackVersion)
                    ? VexModpackVersion
                    : releases.FirstOrDefault();

            VersionComboBox.SelectedItem = selected;
            VersionComboBox.IsEnabled = releases.Count > 0;
            VersionStatusText.Text = releases.Count == 0
                ? "Mojang did not return any release versions."
                : $"Loaded {releases.Count} official release versions.";
            UpdateModpackStatus(selected);
        }
        catch (Exception ex)
        {
            VersionStatusText.Text = "Could not load versions. Check your internet connection and retry.";
            MessageBox.Show(
                $"Could not retrieve Minecraft versions from Mojang.\n\n{ex.Message}",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Warning);
        }
        finally
        {
            _loadingVersions = false;
        }
    }

    private void VersionComboBox_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (_loadingVersions || VersionComboBox.SelectedItem is not string version)
            return;

        _settings.SelectedVersion = version;
        _settings.Save();
        UpdateModpackStatus(version);
    }

    private void UpdateModpackStatus(string? version)
    {
        if (ModpackStatusText is null)
            return;

        ModpackStatusText.Text = version == VexModpackVersion
            ? "Vex Modpack profile selected"
            : $"No Vex modpack for {version ?? "this version"}. Vanilla game profile.";
    }

    private void RefreshGameDirectory()
    {
        var path = _settings.GameDirectory;
        GameDirectoryText.Text = path;
        GameDirectoryText.ToolTip = path;
    }

    private void ChooseFolder_Click(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFolderDialog
        {
            Title = "Choose your Minecraft game directory",
            InitialDirectory = Directory.Exists(_settings.GameDirectory)
                ? _settings.GameDirectory
                : Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData)
        };

        if (dialog.ShowDialog() != true)
            return;

        _settings.GameDirectory = dialog.FolderName;
        _settings.Save();
        RefreshGameDirectory();
    }

    private void OpenFolder_Click(object sender, RoutedEventArgs e)
    {
        var path = _settings.GameDirectory;
        if (string.IsNullOrWhiteSpace(path) || !Directory.Exists(path))
        {
            MessageBox.Show(
                "The selected Minecraft folder does not exist yet. Choose an existing folder first.",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Information);
            return;
        }

        Process.Start(new ProcessStartInfo
        {
            FileName = path,
            UseShellExecute = true
        });
    }

    private void PlayButton_Click(object sender, RoutedEventArgs e)
    {
        var version = VersionComboBox.SelectedItem as string ?? "none";
        var profile = version == VexModpackVersion ? "Vex Modpack" : "Vanilla";
        MessageBox.Show(
            $"Selected profile: {profile}\nMinecraft version: {version}\n\nGame installation, Microsoft sign-in and modpack deployment are the next implementation steps.",
            "Vex Client",
            MessageBoxButton.OK,
            MessageBoxImage.Information);
    }
}