using System.IO;
using System.Text;
using System.Windows;
using System.Windows.Threading;

namespace VexClient.Launcher;

public partial class App : Application
{
    private static readonly string LogDirectory = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "VexClient",
        "Logs");

    private static readonly string StartupLogPath = Path.Combine(LogDirectory, "startup.log");

    protected override void OnStartup(StartupEventArgs e)
    {
        DispatcherUnhandledException += OnDispatcherUnhandledException;
        AppDomain.CurrentDomain.UnhandledException += OnDomainUnhandledException;
        TaskScheduler.UnobservedTaskException += OnUnobservedTaskException;

        try
        {
            WriteLog("========== Vex Client startup ==========");
            WriteLog($"OS: {Environment.OSVersion}");
            WriteLog($"64-bit process: {Environment.Is64BitProcess}");
            WriteLog($".NET: {Environment.Version}");
            base.OnStartup(e);

            var window = new MainWindow();
            MainWindow = window;
            window.Show();
            WriteLog("Main window displayed successfully.");
        }
        catch (Exception ex)
        {
            WriteLog("FATAL STARTUP ERROR", ex);
            MessageBox.Show(
                $"Vex Client could not start. A diagnostic log was saved here:\n{StartupLogPath}\n\n{ex.Message}",
                "Vex Client startup error",
                MessageBoxButton.OK,
                MessageBoxImage.Error);
            Shutdown(-1);
        }
    }

    private void OnDispatcherUnhandledException(object sender, DispatcherUnhandledExceptionEventArgs e)
    {
        WriteLog("UNHANDLED UI EXCEPTION", e.Exception);
        MessageBox.Show(
            $"Vex Client encountered an error. Details were saved to:\n{StartupLogPath}\n\n{e.Exception.Message}",
            "Vex Client error",
            MessageBoxButton.OK,
            MessageBoxImage.Error);
        e.Handled = true;
    }

    private static void OnDomainUnhandledException(object? sender, UnhandledExceptionEventArgs e)
    {
        if (e.ExceptionObject is Exception ex)
            WriteLog("UNHANDLED APPDOMAIN EXCEPTION", ex);
        else
            WriteLog($"UNHANDLED APPDOMAIN EXCEPTION: {e.ExceptionObject}");
    }

    private static void OnUnobservedTaskException(object? sender, UnobservedTaskExceptionEventArgs e)
    {
        WriteLog("UNOBSERVED TASK EXCEPTION", e.Exception);
        e.SetObserved();
    }

    private static void WriteLog(string message, Exception? exception = null)
    {
        try
        {
            Directory.CreateDirectory(LogDirectory);
            var builder = new StringBuilder()
                .AppendLine($"[{DateTimeOffset.Now:O}] {message}");

            if (exception is not null)
                builder.AppendLine(exception.ToString());

            File.AppendAllText(StartupLogPath, builder.AppendLine().ToString());
        }
        catch
        {
            // Diagnostics must never prevent the launcher from opening.
        }
    }
}
