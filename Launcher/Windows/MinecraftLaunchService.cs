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
    string? XboxUserId = null);

public sealed class MinecraftLaunchService
{
    public Process Launch(
        string javaExecutable,
        string version,
        string gameDirectory,
        MinecraftAccount account,
        string launcherVersion = "1.0.0")
    {
        if (!File.Exists(javaExecutable))
            throw new FileNotFoundException("The selected Java executable was not found.", javaExecutable);

        if (string.IsNullOrWhiteSpace(account.PlayerName) ||
            string.IsNullOrWhiteSpace(account.PlayerUuid) ||
            string.IsNullOrWhiteSpace(account.MinecraftAccessToken) ||
            string.IsNullOrWhiteSpace(account.ClientId))
            throw new InvalidOperationException("A verified Microsoft/Minecraft account is required before launching.");

        var versionDirectory = Path.Combine(gameDirectory, "versions", version);
        var metadataPath = Path.Combine(versionDirectory, version + ".json");
        var clientJar = Path.Combine(versionDirectory, version + ".jar");
        var nativesDirectory = Path.Combine(versionDirectory, "natives");

        if (!File.Exists(metadataPath) || !File.Exists(clientJar))
            throw new FileNotFoundException("This Minecraft version is not installed. Install it before launching.", metadataPath);

        using var metadata = JsonDocument.Parse(File.ReadAllBytes(metadataPath));
        var root = metadata.RootElement;

        var assetIndex = root.TryGetProperty("assetIndex", out var index) &&
                         index.TryGetProperty("id", out var id)
            ? id.GetString() ?? version
            : version;

        var placeholders = new Dictionary<string, string>(StringComparer.Ordinal)
        {
            ["auth_player_name"] = account.PlayerName,
            ["version_name"] = version,
            ["game_directory"] = gameDirectory,
            ["assets_root"] = Path.Combine(gameDirectory, "assets"),
            ["assets_index_name"] = assetIndex,
            ["auth_uuid"] = account.PlayerUuid.Replace("-", string.Empty),
            ["auth_access_token"] = account.MinecraftAccessToken,
            ["clientid"] = account.ClientId,
            ["auth_xuid"] = account.XboxUserId ?? string.Empty,
            ["user_type"] = "msa",
            ["version_type"] = root.TryGetProperty("type", out var type) ? type.GetString() ?? "release" : "release",
            ["natives_directory"] = nativesDirectory,
            ["launcher_name"] = "VexClient",
            ["launcher_version"] = launcherVersion,
            ["classpath_separator"] = Path.PathSeparator.ToString()
        };

        var classpathEntries = GetClasspathEntries(root, gameDirectory);
        classpathEntries.Add(clientJar);
        placeholders["classpath"] = string.Join(Path.PathSeparator, classpathEntries);

        var arguments = new List<string>();
        if (root.TryGetProperty("arguments", out var argumentRoot) &&
            argumentRoot.TryGetProperty("jvm", out var jvmArguments))
        {
            arguments.AddRange(ReadArguments(jvmArguments, placeholders));
        }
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

        arguments.Add(mainClass);

        if (root.TryGetProperty("arguments", out argumentRoot) &&
            argumentRoot.TryGetProperty("game", out var gameArguments))
        {
            arguments.AddRange(ReadArguments(gameArguments, placeholders));
        }
        else if (root.TryGetProperty("minecraftArguments", out var legacyArguments))
        {
            var legacy = legacyArguments.GetString() ?? string.Empty;
            arguments.AddRange(legacy.Split(' ', StringSplitOptions.RemoveEmptyEntries)
                .Select(value => ReplacePlaceholders(value, placeholders)));
        }
        else
        {
            throw new InvalidDataException("Minecraft version metadata does not contain game arguments.");
        }

        var startInfo = new ProcessStartInfo
        {
            FileName = javaExecutable,
            WorkingDirectory = gameDirectory,
            UseShellExecute = false,
            CreateNoWindow = false
        };

        foreach (var argument in arguments)
            startInfo.ArgumentList.Add(argument);

        return Process.Start(startInfo)
            ?? throw new InvalidOperationException("Windows could not start the Minecraft process.");
    }

    private static List<string> GetClasspathEntries(JsonElement root, string gameDirectory)
    {
        var entries = new List<string>();
        if (!root.TryGetProperty("libraries", out var libraries))
            return entries;

        foreach (var library in libraries.EnumerateArray())
        {
            if (!IsAllowed(library) ||
                !library.TryGetProperty("downloads", out var downloads) ||
                !downloads.TryGetProperty("artifact", out var artifact) ||
                !artifact.TryGetProperty("path", out var pathElement))
                continue;

            var relativePath = pathElement.GetString();
            if (string.IsNullOrWhiteSpace(relativePath))
                continue;

            var fullPath = Path.GetFullPath(Path.Combine(
                gameDirectory,
                "libraries",
                relativePath.Replace('/', Path.DirectorySeparatorChar)));

            var librariesRoot = Path.GetFullPath(Path.Combine(gameDirectory, "libraries")) +
                                Path.DirectorySeparatorChar;
            if (!fullPath.StartsWith(librariesRoot, StringComparison.OrdinalIgnoreCase))
                throw new InvalidDataException("A library path points outside the libraries directory.");

            if (File.Exists(fullPath))
                entries.Add(fullPath);
        }

        return entries.Distinct(StringComparer.OrdinalIgnoreCase).ToList();
    }

    private static IEnumerable<string> ReadArguments(
        JsonElement argumentList,
        IReadOnlyDictionary<string, string> placeholders)
    {
        foreach (var item in argumentList.EnumerateArray())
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
            {
                yield return ReplacePlaceholders(value.GetString() ?? string.Empty, placeholders);
            }
            else if (value.ValueKind == JsonValueKind.Array)
            {
                foreach (var entry in value.EnumerateArray())
                {
                    if (entry.ValueKind == JsonValueKind.String)
                        yield return ReplacePlaceholders(entry.GetString() ?? string.Empty, placeholders);
                }
            }
        }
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

    private static string ReplacePlaceholders(
        string value,
        IReadOnlyDictionary<string, string> placeholders)
    {
        foreach (var placeholder in placeholders)
            value = value.Replace("${" + placeholder.Key + "}", placeholder.Value, StringComparison.Ordinal);
        return value;
    }
}
