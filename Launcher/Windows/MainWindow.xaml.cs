using System.Windows;

namespace VexClient.Launcher;

public partial class MainWindow : Window
{
    public MainWindow()
    {
        InitializeComponent();
    }

    private void PlayButton_Click(object sender, RoutedEventArgs e)
    {
        MessageBox.Show(
            "The launcher interface is in place. Minecraft installation and secure Microsoft sign-in are the next implementation steps.",
            "Vex Client",
            MessageBoxButton.OK,
            MessageBoxImage.Information);
    }
}