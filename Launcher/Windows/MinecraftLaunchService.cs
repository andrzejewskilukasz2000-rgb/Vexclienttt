using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text.Json;

namespace VexClient.Launcher;

public sealed record MinecraftAccount(
    string PlayerName,
    string PlayerUuid,
    string MinecraftAccessToken,
    string ClientId,
    string? XboxUserId = null,
    string UserType = "msa");

public sealed class MinecraftLaunchService
{
    public Process Launch(
        string javaExecutable,
        string baseVersion,
        string gameDirectory,
        MinecraftAccount account,
        string? fabricProfileId = null,
        string launcherVersion = "1.0.0",
        int maxMemoryMb = 4096,
        string optimizationProfile = "Balanced")
    {
        if (!File.Exists(javaExecutable))
            throw new FileNotFoundException("The selected Java executable was not found.", javaExecutable);

        if (string.IsNullOrWhiteSpace(account.PlayerName) ||
            string.IsNullOrWhiteSpace(account.PlayerUuid) ||
            string.IsNullOrWhiteSpace(account.MinecraftAccessToken) ||
            (account.UserType == "msa" && string.IsNullOrWhiteSpace(account.ClientId)) ||
            (account.UserType != "msa" && account.UserType != "legacy"))
            throw new InvalidOperationException("A valid Microsoft or offline test profile is required before launching.");

        var baseVersionDirectory = Path.Combine(gameDirectory, "versions", baseVersion);
        var baseMetadataPath = Path.Combine(baseVersionDirectory, baseVersion + ".json");
        var clientJar = Path.Combine(baseVersionDirectory, baseVersion + ".jar");
        var nativesDirectory = Path.Combine(baseVersionDirectory, "natives");

        if (!File.Exists(baseMetadataPath) || !File.Exists(clientJar))
            throw new FileNotFoundException("This Minecraft version is not installed. Install it before launching.", baseMetadataPath);

        using var baseDocument = JsonDocument.Parse(File.ReadAllBytes(baseMetadataPath));
        JsonDocument? profileDocument = null;
        try
        {
            JsonElement root = baseDocument.RootElement;
            var launchVersionId = baseVersion;

            if (!string.IsNullOrWhiteSpace(fabricProfileId))
            {
                var fabricMetadataPath = Path.Combine(gameDirectory, "versions", fabricProfileId, fabricProfileId + ".json");
                if (!File.Exists(fabricMetadataPath))
                    throw new FileNotFoundException("The Fabric profile metadata was not found. Install the Vex profile first.", fabricMetadataPath);

                profileDocument = JsonDocument.Parse(File.ReadAllBytes(fabricMetadataPath));
                var fabricRoot = profileDocument.RootElement;

                if (!fabricRoot.TryGetProperty("inheritsFrom", out var inherited) ||
                    !string.Equals(inherited.GetString(), baseVersion, StringComparison.Ordinal))
                    throw new InvalidDataException("The selected Fabric profile does not inherit from the selected Minecraft version.");

                root = fabricRoot;
                launchVersionId = fabricProfileId;
            }

            var libraries = GetLibraries(baseDocument.RootElement, gameDirectory, "Minecraft");
            if (profileDocument is not null)
                libraries.AddRange(GetLibraries(profileDocument.RootElement, gameDirectory, "Fabric"));

            libraries = libraries.Distinct(StringComparer.OrdinalIgnoreCase).ToList();
            if (libraries.Count == 0)
                throw new InvalidDataException("No Minecraft libraries were found. Reinstall the selected profile before launching.");

            var assetIndex = GetAssetIndex(baseDocument.RootElement);
            var placeholders = new Dictionary<string, string>(StringComparer.Ordinal)
            {
                ["auth_player_name"] = account.PlayerName,
                ["version_name"] = launchVersionId,
                ["game_directory"] = gameDirectory,
                ["assets_root"] = Path.Combine(gameDirectory, "assets"),
                ["assets_index_name"] = assetIndex,
                ["auth_uuid"] = account.PlayerUuid.Replace("-", string.Empty),
                ["auth_access_token"] = account.MinecraftAccessToken,
                ["clientid"] = account.ClientId,
                ["auth_xuid"] = account.XboxUserId ?? string.Empty,
                ["user_type"] = account.UserType,
                ["version_type"] = "release",
                ["natives_directory"] = nativesDirectory,
                ["library_directory"] = Path.Combine(gameDirectory, "libraries"),
                ["launcher_name"] = "VexClient",
                ["launcher_version"] = launcherVersion,
                ["classpath_separator"] = Path.PathSeparator.ToString(),
                ["classpath"] = string.Join(Path.PathSeparator, libraries.Append(clientJar).Distinct(StringComparer.OrdinalIgnoreCase))
            };

            var arguments = new List<string>();
            var baseJvm = GetArgumentArray(baseDocument.RootElement, "jvm");
            var profileJvm = profileDocument is null ? Array.Empty<JsonElement>() : GetArgumentArray(profileDocument.RootElement, "jvm");
            var jvmArguments = profileDocument is null
                ? baseJvm
                : baseJvm.Concat(profileJvm).ToArray();

            if (jvmArguments.Length > 0)
                arguments.AddRange(ReadArguments(jvmArguments, placeholders));
            else
            {
                arguments.Add("-Djava.library.path=" + nativesDirectory);
                arguments.Add("-cp");
                arguments.Add(placeholders["classpath"]);
            }

            var mainClass = root.TryGetProperty("mainClass", out var mainClassElement)
                ? mainClassElement.GetString()
                : null;
            if (string.IsNullOrWhiteSpace(mainClass))
                throw new InvalidDataException("Minecraft version metadata does not contain a mainClass.");

            // Vex memory and garbage-collector settings are added before the main class.
            // Clamp memory to a safe range and use only stable Java options.
            maxMemoryMb = Math.Clamp(maxMemoryMb, 2048, 12288);
            arguments.Add("-Xms512M");
            arguments.Add($"-Xmx{maxMemoryMb}M");
            arguments.Add("-XX:+UseG1GC");
            if (optimizationProfile.Equals("Performance", StringComparison.OrdinalIgnoreCase))
            {
                arguments.Add("-XX:MaxGCPauseMillis=80");
                arguments.Add("-XX:+ParallelRefProcEnabled");
            }
            else if (optimizationProfile.Equals("Balanced", StringComparison.OrdinalIgnoreCase))
            {
                arguments.Add("-XX:MaxGCPauseMillis=100");
                arguments.Add("-XX:+ParallelRefProcEnabled");
            }

            arguments.Add(mainClass);

            var baseGame = GetArgumentArray(baseDocument.RootElement, "game");
            var profileGame = profileDocument is null ? Array.Empty<JsonElement>() : GetArgumentArray(profileDocument.RootElement, "game");
            var gameArguments = profileDocument is null
                ? baseGame
                : baseGame.Concat(profileGame).ToArray();

            if (gameArguments.Length > 0)
                arguments.AddRange(ReadArguments(gameArguments, placeholders));
            else if (baseDocument.RootElement.TryGetProperty("minecraftArguments", out var legacyArguments))
            {
                var legacy = legacyArguments.GetString() ?? string.Empty;
                arguments.AddRange(legacy.Split(' ', StringSplitOptions.RemoveEmptyEntries)
                    .Select(value => ReplacePlaceholders(value, placeholders)));
            }
            else
                throw new InvalidDataException("Minecraft version metadata does not contain game arguments.");

            var logDirectory = Path.Combine(gameDirectory, "logs");
            Directory.CreateDirectory(logDirectory);
            var launchLogPath = Path.Combine(logDirectory, "vex-launcher.log");
            File.WriteAllText(launchLogPath,
                $"VEX launch started: {DateTimeOffset.Now:O}{Environment.NewLine}" +
                $"Java: {javaExecutable}{Environment.NewLine}" +
                $"Minecraft: {baseVersion}{Environment.NewLine}" +
                $"Profile: {launchVersionId}{Environment.NewLine}" +
                $"Libraries: {libraries.Count}{Environment.NewLine}" +
                $"Native directory exists: {Directory.Exists(nativesDirectory)}{Environment.NewLine}");

            var startInfo = new ProcessStartInfo
            {
                FileName = javaExecutable,
                WorkingDirectory = gameDirectory,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true
            };

            foreach (var argument in arguments)
                startInfo.ArgumentList.Add(argument);

            var process = Process.Start(startInfo)
                ?? throw new InvalidOperationException("Windows could not start the Minecraft process.");

            var logLock = new object();
            void AppendLog(string? line)
            {
                if (line is null) return;
                lock (logLock)
                    File.AppendAllText(launchLogPath, line + Environment.NewLine);
            }

            process.OutputDataReceived += (_, eventArgs) => AppendLog(eventArgs.Data);
            process.ErrorDataReceived += (_, eventArgs) => AppendLog("[stderr] " + eventArgs.Data);
            process.BeginOutputReadLine();
            process.BeginErrorReadLine();
            process.Exited += (_, _) =>
            {
                lock (logLock)
                    File.AppendAllText(launchLogPath,
                        $"{Environment.NewLine}Minecraft process exited with code {process.ExitCode} at {DateTimeOffset.Now:O}{Environment.NewLine}");
            };
            process.EnableRaisingEvents = true;
            return process;
        }
        finally
        {
            profileDocument?.Dispose();
        }
    }

    private static string GetAssetIndex(JsonElement root)
    {
        if (root.TryGetProperty("assetIndex", out var index) &&
            index.TryGetProperty("id", out var id))
            return id.GetString() ?? "legacy";
        return "legacy";
    }

    private static JsonElement[] GetArgumentArray(JsonElement root, string key)
    {
        if (root.TryGetProperty("arguments", out var args) &&
            args.TryGetProperty(key, out var list) &&
            list.ValueKind == JsonValueKind.Array)
            return list.EnumerateArray().ToArray();
        return [];
    }

    private static List<string> GetLibraries(JsonElement root, string gameDirectory, string source)
    {
        var entries = new List<string>();
        var missing = new List<string>();
        if (!root.TryGetProperty("libraries", out var libraries))
            return entries;

        foreach (var library in libraries.EnumerateArray())
        {
            if (!IsAllowed(library))
                continue;

            string? relativePath = null;
            if (library.TryGetProperty("downloads", out var downloads) &&
                downloads.TryGetProperty("artifact", out var artifact) &&
                artifact.TryGetProperty("path", out var pathElement))
            {
                relativePath = pathElement.GetString();
            }
            else if (library.TryGetProperty("name", out var nameElement))
            {
                relativePath = GetMavenLibraryPath(nameElement.GetString());
            }

            if (string.IsNullOrWhiteSpace(relativePath))
                continue;

            var fullPath = Path.GetFullPath(Path.Combine(
                gameDirectory,
                "libraries",
                relativePath.Replace('/', Path.DirectorySeparatorChar)));
            var librariesRoot = Path.GetFullPath(Path.Combine(gameDirectory, "libraries")) + Path.DirectorySeparatorChar;
            if (!fullPath.StartsWith(librariesRoot, StringComparison.OrdinalIgnoreCase))
                throw new InvalidDataException("A library path points outside the libraries directory.");

            if (File.Exists(fullPath))
                entries.Add(fullPath);
            else
                missing.Add(relativePath);
        }

        if (missing.Count > 0)
        {
            var preview = string.Join(Environment.NewLine, missing.Take(12));
            throw new FileNotFoundException(
                $"{source} profile is missing {missing.Count} required library file(s). Reinstall the profile. Missing files:{Environment.NewLine}{preview}");
        }

        return entries;
    }

    private static string? GetMavenLibraryPath(string? coordinate)
    {
        if (string.IsNullOrWhiteSpace(coordinate))
            return null;

        var extension = "jar";
        var atIndex = coordinate.IndexOf('@');
        if (atIndex >= 0)
        {
            extension = coordinate[(atIndex + 1)..];
            coordinate = coordinate[..atIndex];
        }

        var parts = coordinate.Split(':');
        if (parts.Length < 3 || parts.Length > 4 ||
            parts.Any(string.IsNullOrWhiteSpace) ||
            extension.Contains('/') || extension.Contains('\\'))
            return null;

        var groupPath = parts[0].Replace('.', '/');
        var artifact = parts[1];
        var version = parts[2];
        var classifier = parts.Length == 4 ? "-" + parts[3] : string.Empty;
        return $"{groupPath}/{artifact}/{version}/{artifact}-{version}{classifier}.{extension}";
    }

    private static bool IsAllowed(JsonElement item) =>
        !item.TryGetProperty("rules", out var rules) || RulesAllow(rules);

    private static bool RulesAllow(JsonElement rules)
    {
        var allowed = false;
        foreach (var rule in rules.EnumerateArray())
        {
            if (!RuleMatches(rule))
                continue;

            allowed = rule.TryGetProperty("action", out var action) &&
                      action.GetString() == "allow";
        }
        return allowed;
    }

    private static bool RuleMatches(JsonElement rule)
    {
        if (rule.TryGetProperty("os", out var os))
        {
            if (os.TryGetProperty("name", out var name) &&
                !string.Equals(name.GetString(), "windows", StringComparison.OrdinalIgnoreCase))
                return false;

            if (os.TryGetProperty("arch", out var arch) &&
                !string.Equals(arch.GetString(), GetArchitecture(), StringComparison.OrdinalIgnoreCase))
                return false;
        }

        if (rule.TryGetProperty("features", out var features))
        {
            foreach (var feature in features.EnumerateObject())
            {
                if (feature.Value.ValueKind == JsonValueKind.True)
                    return false;
            }
        }

        return true;
    }

    private static string GetArchitecture() => RuntimeInformation.OSArchitecture switch
    {
        Architecture.X86 => "x86",
        Architecture.X64 => "x86_64",
        Architecture.Arm64 => "arm64",
        Architecture.Arm => "arm",
        _ => "unknown"
    };

    private static IEnumerable<string> ReadArguments(
        IEnumerable<JsonElement> argumentList,
        IReadOnlyDictionary<string, string> placeholders)
    {
        foreach (var item in argumentList)
        {
            if (item.ValueKind == JsonValueKind.String)
            {
                yield return ReplacePlaceholders(item.GetString() ?? string.Empty, placeholders);
                continue;
            }

            if (item.ValueKind != JsonValueKind.Object)
                continue;

            if (item.TryGetProperty("rules", out var rules) && !RulesAllow(rules))
                continue;

            if (!item.TryGetProperty("value", out var value))
                continue;

            if (value.ValueKind == JsonValueKind.String)
                yield return ReplacePlaceholders(value.GetString() ?? string.Empty, placeholders);
            else if (value.ValueKind == JsonValueKind.Array)
                foreach (var entry in value.EnumerateArray())
                    if (entry.ValueKind == JsonValueKind.String)
                        yield return ReplacePlaceholders(entry.GetString() ?? string.Empty, placeholders);
        }
    }

    private static string ReplacePlaceholders(
        string value,
        IReadOnlyDictionary<string, string> placeholders)
    {
        foreach (var placeholder in placeholders)
            value = value.Replace("${" + placeholder.Key + "}", placeholder.Value, StringComparison.Ordinal);
        return value;
    }
}
