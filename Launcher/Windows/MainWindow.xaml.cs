using System.Diagnostics;
using System.IO;
using System.Windows;
using Microsoft.Win32;

namespace VexClient.Launcher;

public partial class MainWindow : Window
{
    private readonly LauncherSettings _settings = LauncherSettings.Load();

    public MainWindow()
    {
        InitializeComponent();
        if (string.IsNullOrWhiteSpace(_settings.GameDirectory))
            _settings.GameDirectory = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
                ".minecraft");

        RefreshGameDirectory();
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
        MessageBox.Show(
            "The launcher is not ready to start the game yet. The next development step is official Microsoft sign-in and version installation.",
            "Vex Client",
            MessageBoxButton.OK,
            MessageBoxImage.Information);
    }
}