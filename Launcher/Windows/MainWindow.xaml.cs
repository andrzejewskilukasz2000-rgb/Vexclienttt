using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using Microsoft.Win32;

namespace VexClient.Launcher;

public partial class MainWindow : Window
{
    private const string VersionManifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private const string FabricMetaUrl = "https://meta.fabricmc.net/v2";
    private const string VexModpackVersion = "1.21.11";
    private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromMinutes(5) };
    private readonly LauncherSettings _settings = LauncherSettings.Load();
    private readonly MicrosoftAuthService _authService = new();
    private MinecraftAccount? _signedInAccount;
    private bool _loadingVersions;
    private bool _installing;
    private bool _signingIn;
    private bool _launching;
    private bool _isFullscreen;
    private WindowStyle _previousWindowStyle;
    private ResizeMode _previousResizeMode;
    private WindowState _previousWindowState;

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


    private void MainWindow_PreviewKeyDown(object sender, KeyEventArgs e)
    {
        // Laptop Fn+F11 normally reaches Windows as the same F11 key event.
        if (e.Key == Key.F11 || e.SystemKey == Key.F11)
        {
            ToggleFullscreen();
            e.Handled = true;
        }
    }

    private void ToggleFullscreen()
    {
        if (!_isFullscreen)
        {
            _previousWindowStyle = WindowStyle;
            _previousResizeMode = ResizeMode;
            _previousWindowState = WindowState;
            WindowState = WindowState.Normal;
            WindowStyle = WindowStyle.None;
            ResizeMode = ResizeMode.NoResize;
            WindowState = WindowState.Maximized;
            _isFullscreen = true;
            return;
        }

        WindowState = WindowState.Normal;
        WindowStyle = _previousWindowStyle;
        ResizeMode = _previousResizeMode;
        WindowState = _previousWindowState;
        _isFullscreen = false;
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
            if (SelectedVersionText is not null)
                SelectedVersionText.Text = selected is null
                    ? "CURRENT VERSION: not selected"
                    : $"CURRENT VERSION: {selected}";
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

        if (SelectedVersionText is not null)
            SelectedVersionText.Text = string.IsNullOrWhiteSpace(version)
                ? "CURRENT VERSION: not selected"
                : $"CURRENT VERSION: {version}";

        var hasVexPack = version == VexModpackVersion;
        if (OfficialVexBadge is not null)
            OfficialVexBadge.Visibility = hasVexPack ? Visibility.Visible : Visibility.Collapsed;

        ModpackStatusText.Text = hasVexPack
            ? "Vex Modpack profile selected"
            : $"Vanilla profile selected for {version ?? "this version"}.";

        if (InstallProfileButton is not null)
        {
            InstallProfileButton.IsEnabled = !string.IsNullOrWhiteSpace(version) && !_installing;
            InstallProfileButton.Content = hasVexPack ? "INSTALL GAME + VEX FABRIC" : "INSTALL VANILLA VERSION";
        }

        if (InstallStatusText is not null)
            InstallStatusText.Text = hasVexPack
                ? "Downloads official Minecraft files, then installs Fabric into the isolated Vex profile."
                : "Downloads the official Minecraft files into this isolated Vanilla profile.";

        RefreshProfileDirectory();
    }

    private async void InstallProfile_Click(object sender, RoutedEventArgs e)
    {
        if (_installing || VersionComboBox.SelectedItem is not string selectedVersion)
            return;

        _installing = true;
        InstallProfileButton.IsEnabled = false;
        InstallProfileButton.Content = "INSTALLING...";
        InstallStatusText.Text = "Preparing Fabric installation...";

        try
        {
            var profileDirectory = GetSelectedProfileDirectory();
            var installer = new MinecraftInstaller(Http);
            var progress = new Progress<string>(message => InstallStatusText.Text = message);
            await installer.InstallAsync(selectedVersion, profileDirectory, progress);

            if (selectedVersion == VexModpackVersion)
            {
                await InstallFabricProfileAsync();
                InstallStatusText.Text = "Minecraft and Fabric installed. Custom Vex mods are the next step.";
            }
            else
            {
                InstallStatusText.Text = $"Minecraft {selectedVersion} installed in its isolated Vanilla profile.";
            }
            MessageBox.Show(
                selectedVersion == VexModpackVersion
                    ? "Minecraft 1.21.11 and Fabric were installed. The custom Vex mods have not been added yet."
                    : $"Minecraft {selectedVersion} was installed into its own Vanilla profile.",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Information);
        }
        catch (Exception ex)
        {
            InstallStatusText.Text = "Installation failed. See the error message.";
            MessageBox.Show(
                $"Could not install the selected Minecraft profile.\n\n{ex.Message}",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Error);
        }
        finally
        {
            _installing = false;
            UpdateModpackStatus(VersionComboBox.SelectedItem as string);
        }
    }

    private async Task InstallFabricProfileAsync()
    {
        var profileDirectory = GetSelectedProfileDirectory();
        Directory.CreateDirectory(profileDirectory);

        var java = FindJavaExecutable();
        if (java is null)
            throw new InvalidOperationException(
                "Java was not found. Minecraft 1.21.11 needs Java 21. Install a trusted Java 21 runtime, then restart Vex Client.");

        InstallStatusText.Text = "Checking Fabric support for Minecraft 1.21.11...";
        var loaderUrl = $"{FabricMetaUrl}/versions/loader/{VexModpackVersion}";
        using var loaderResponse = await Http.GetAsync(loaderUrl);
        loaderResponse.EnsureSuccessStatusCode();

        await using var loaderStream = await loaderResponse.Content.ReadAsStreamAsync();
        using var loaderDocument = await JsonDocument.ParseAsync(loaderStream);
        var loaders = loaderDocument.RootElement;

        var loaderVersion = loaders.EnumerateArray()
            .Select(item => item.GetProperty("loader").GetProperty("version").GetString())
            .FirstOrDefault(value => !string.IsNullOrWhiteSpace(value));

        if (string.IsNullOrWhiteSpace(loaderVersion))
            throw new InvalidOperationException("Fabric does not currently list a loader for Minecraft 1.21.11.");

        InstallStatusText.Text = $"Downloading Fabric installer (Loader {loaderVersion})...";
        using var installerResponse = await Http.GetAsync($"{FabricMetaUrl}/versions/installer");
        installerResponse.EnsureSuccessStatusCode();

        await using var installerStream = await installerResponse.Content.ReadAsStreamAsync();
        using var installerDocument = await JsonDocument.ParseAsync(installerStream);
        var installerVersion = installerDocument.RootElement[0].GetProperty("version").GetString();

        if (string.IsNullOrWhiteSpace(installerVersion))
            throw new InvalidOperationException("Fabric did not return an installer version.");

        var installerUrl = $"https://maven.fabricmc.net/net/fabricmc/fabric-installer/{installerVersion}/fabric-installer-{installerVersion}.jar";
        var tempInstaller = Path.Combine(Path.GetTempPath(), $"vex-fabric-installer-{installerVersion}.jar");

        using (var download = await Http.GetAsync(installerUrl, HttpCompletionOption.ResponseHeadersRead))
        {
            download.EnsureSuccessStatusCode();
            await using var file = File.Create(tempInstaller);
            await download.Content.CopyToAsync(file);
        }

        try
        {
            InstallStatusText.Text = "Installing Fabric files for Minecraft 1.21.11...";
            var startInfo = new ProcessStartInfo
            {
                FileName = java,
                WorkingDirectory = profileDirectory,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true
            };

            foreach (var argument in new[]
            {
                "-jar", tempInstaller, "client",
                "-dir", profileDirectory,
                "-mcversion", VexModpackVersion,
                "-loader", loaderVersion,
                "-noprofile"
            })
                startInfo.ArgumentList.Add(argument);

            using var process = Process.Start(startInfo)
                ?? throw new InvalidOperationException("Could not start the Fabric installer process.");

            var stdoutTask = process.StandardOutput.ReadToEndAsync();
            var stderrTask = process.StandardError.ReadToEndAsync();
            await process.WaitForExitAsync();

            var stdout = await stdoutTask;
            var stderr = await stderrTask;

            if (process.ExitCode != 0)
                throw new InvalidOperationException(
                    $"Fabric installer exited with code {process.ExitCode}.\n{stderr}\n{stdout}");

            Directory.CreateDirectory(Path.Combine(profileDirectory, "mods"));
            _settings.FabricInstalledFor = VexModpackVersion;
            _settings.Save();
        }
        finally
        {
            try { File.Delete(tempInstaller); } catch { /* Temporary cleanup is best effort. */ }
        }
    }

    private static string? FindJavaExecutable()
    {
        var candidates = new List<string>();

        var javaHome = Environment.GetEnvironmentVariable("JAVA_HOME");
        if (!string.IsNullOrWhiteSpace(javaHome))
            candidates.Add(Path.Combine(javaHome, "bin", "java.exe"));

        var programFiles = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles);
        var programFilesX86 = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86);
        candidates.Add(Path.Combine(programFiles, "Java", "bin", "java.exe"));
        candidates.Add(Path.Combine(programFiles, "Eclipse Adoptium", "bin", "java.exe"));
        candidates.Add(Path.Combine(programFilesX86, "Java", "bin", "java.exe"));

        var pathValue = Environment.GetEnvironmentVariable("PATH");
        if (!string.IsNullOrWhiteSpace(pathValue))
        {
            foreach (var directory in pathValue.Split(Path.PathSeparator, StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
                candidates.Add(Path.Combine(directory, "java.exe"));
        }

        return candidates.FirstOrDefault(File.Exists);
    }

    private string GetSelectedProfileDirectory()
    {
        var version = VersionComboBox.SelectedItem as string ?? _settings.SelectedVersion;
        var profileName = version == VexModpackVersion
            ? "vex-1.21.11"
            : $"vanilla-{version}";

        return Path.Combine(_settings.GameDirectory, "vex-profiles", profileName);
    }

    private void RefreshProfileDirectory()
    {
        if (ProfileDirectoryText is null)
            return;

        var version = VersionComboBox.SelectedItem as string ?? _settings.SelectedVersion;
        var profileType = version == VexModpackVersion ? "Vex" : "Vanilla";
        ProfileDirectoryText.Text = $"{profileType} profile: {GetSelectedProfileDirectory()}";
        ProfileDirectoryText.ToolTip = ProfileDirectoryText.Text;
    }

    private void RefreshGameDirectory()
    {
        var path = _settings.GameDirectory;
        GameDirectoryText.Text = path;
        GameDirectoryText.ToolTip = path;
        RefreshProfileDirectory();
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
        var path = GetSelectedProfileDirectory();
        if (string.IsNullOrWhiteSpace(path) || !Directory.Exists(path))
        {
            MessageBox.Show(
                "The selected profile folder does not exist yet. Install the profile first or choose another Minecraft root folder.",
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

    private async void SignInButton_Click(object sender, RoutedEventArgs e)
    {
        if (_signingIn)
            return;

        _signingIn = true;
        SignInButton.IsEnabled = false;
        SignInButton.Content = "WAITING FOR MICROSOFT...";
        AccountStatusText.Text = "Starting secure Microsoft device sign-in...";

        var deviceCodePromptShown = false;

        try
        {
            _signedInAccount = await _authService.SignInAsync(async (message, userCode) =>
            {
                await Dispatcher.InvokeAsync(() =>
                {
                    AccountStatusText.Text = message;
                    SignInButton.Content = "WAITING FOR MICROSOFT...";
                    SignInButton.IsEnabled = false;

                    // MSAL device-code flow does not open a browser by itself.
                    // Open the official Microsoft device-login page when the code arrives.
                    if (!deviceCodePromptShown && !string.IsNullOrWhiteSpace(userCode))
                    {
                        deviceCodePromptShown = true;

                        try
                        {
                            Process.Start(new ProcessStartInfo
                            {
                                FileName = "https://microsoft.com/devicelogin",
                                UseShellExecute = true
                            });
                        }
                        catch
                        {
                            // The code is still shown below so the user can open the page manually.
                        }

                        try
                        {
                            Clipboard.SetText(userCode);
                        }
                        catch
                        {
                            // Clipboard access is optional; the full code remains visible in the dialog.
                        }

                        MessageBox.Show(
                            "Open https://microsoft.com/devicelogin and paste ONLY the code shown below.\n\n" +
                            userCode +
                            "\n\nOnly the short code was copied to your clipboard. Do not paste the full instruction sentence.",
                            "Sign in to Microsoft",
                            MessageBoxButton.OK,
                            MessageBoxImage.Information);
                    }
                });
            });

            AccountNameText.Text = _signedInAccount.PlayerName;
            AccountStatusText.Text = "Minecraft Java ownership verified. Account connected for this session.";
            SignInButton.Content = "MICROSOFT ACCOUNT CONNECTED";
            SignInButton.IsEnabled = false;
        }
        catch (OperationCanceledException)
        {
            AccountStatusText.Text = "Microsoft sign-in was cancelled.";
            SignInButton.Content = "SIGN IN WITH MICROSOFT";
            SignInButton.IsEnabled = true;
        }
        catch (Exception ex)
        {
            _signedInAccount = null;
            AccountNameText.Text = "Not signed in";
            AccountStatusText.Text = ex.Message;
            SignInButton.Content = "TRY MICROSOFT SIGN-IN AGAIN";
            SignInButton.IsEnabled = true;
            MessageBox.Show(
                ex.Message,
                "Vex Client account sign-in",
                MessageBoxButton.OK,
                MessageBoxImage.Warning);
        }
        finally
        {
            _signingIn = false;
        }
    }

    private async void PlayButton_Click(object sender, RoutedEventArgs e)
    {
        if (_launching)
            return;

        if (_signedInAccount is null)
        {
            AccountStatusText.Text = "Sign in with Microsoft before launching Minecraft.";
            MessageBox.Show(
                "Connect the Microsoft account that owns Minecraft Java Edition, then press PLAY again.",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Information);
            return;
        }

        if (VersionComboBox.SelectedItem is not string version)
        {
            MessageBox.Show("Select a Minecraft version first.", "Vex Client",
                MessageBoxButton.OK, MessageBoxImage.Information);
            return;
        }

        var profileDirectory = GetSelectedProfileDirectory();
        var java = FindJavaExecutable();
        if (java is null)
        {
            MessageBox.Show(
                version == VexModpackVersion
                    ? "Java 21 was not found. Install a Java 21 runtime and make sure java.exe is available in PATH or JAVA_HOME."
                    : "Java was not found. Install a compatible Java runtime and make sure java.exe is available in PATH or JAVA_HOME.",
                "Vex Client",
                MessageBoxButton.OK,
                MessageBoxImage.Warning);
            return;
        }

        string? fabricProfileId = null;
        if (version == VexModpackVersion)
        {
            fabricProfileId = FindFabricProfileId(profileDirectory, version);
            if (fabricProfileId is null)
            {
                MessageBox.Show(
                    "The Vex Fabric profile is not installed yet. Click INSTALL GAME + VEX FABRIC, wait for it to finish, then launch again.",
                    "Vex Client",
                    MessageBoxButton.OK,
                    MessageBoxImage.Information);
                return;
            }
        }

        _launching = true;
        PlayButton.IsEnabled = false;
        PlayButton.Content = "STARTING MINECRAFT...";
        InstallStatusText.Text = "Preparing Minecraft launch...";

        try
        {
            var launchService = new MinecraftLaunchService();
            var process = launchService.Launch(
                java,
                version,
                profileDirectory,
                _signedInAccount,
                fabricProfileId);

            InstallStatusText.Text = $"Minecraft {version} started successfully.";
            process.EnableRaisingEvents = true;
            process.Exited += (_, _) => Dispatcher.Invoke(() =>
            {
                InstallStatusText.Text = $"Minecraft {version} has closed.";
                PlayButton.IsEnabled = true;
                PlayButton.Content = "LAUNCH MINECRAFT  →";
                _launching = false;
            });
        }
        catch (Exception ex)
        {
            InstallStatusText.Text = "Minecraft could not be started. See the error message.";
            MessageBox.Show(
                $"Vex Client could not launch Minecraft.\n\n{ex.Message}",
                "Vex Client launch error",
                MessageBoxButton.OK,
                MessageBoxImage.Error);
            _launching = false;
            PlayButton.IsEnabled = true;
            PlayButton.Content = "LAUNCH MINECRAFT  →";
        }
    }

    private static string? FindFabricProfileId(string profileDirectory, string baseVersion)
    {
        var versionsDirectory = Path.Combine(profileDirectory, "versions");
        if (!Directory.Exists(versionsDirectory))
            return null;

        foreach (var directory in Directory.EnumerateDirectories(versionsDirectory)
                     .OrderByDescending(Directory.GetLastWriteTimeUtc))
        {
            var profileId = Path.GetFileName(directory);
            if (!profileId.StartsWith("fabric-loader-", StringComparison.OrdinalIgnoreCase))
                continue;

            var metadataPath = Path.Combine(directory, profileId + ".json");
            if (!File.Exists(metadataPath))
                continue;

            try
            {
                using var document = JsonDocument.Parse(File.ReadAllText(metadataPath));
                var root = document.RootElement;
                if (root.TryGetProperty("inheritsFrom", out var inherited) &&
                    string.Equals(inherited.GetString(), baseVersion, StringComparison.Ordinal))
                    return profileId;
            }
            catch (JsonException)
            {
                // Ignore incomplete or unrelated version metadata.
            }
        }

        return null;
    }
}