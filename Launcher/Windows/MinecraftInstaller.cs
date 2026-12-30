using System.IO;
using System.IO.Compression;
using System.Net.Http;
using System.Security.Cryptography;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using System.Text.Json;

namespace VexClient.Launcher;

public sealed class MinecraftInstaller
{
    private const string ManifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private readonly HttpClient _http;

    public MinecraftInstaller(HttpClient http) => _http = http;

    public async Task InstallAsync(string version, string gameDirectory, IProgress<string>? progress = null, CancellationToken cancellationToken = default)
    {
        progress?.Report("Finding official Minecraft version metadata...");
        using var manifestResponse = await _http.GetAsync(ManifestUrl, cancellationToken);
        manifestResponse.EnsureSuccessStatusCode();
        await using var manifestStream = await manifestResponse.Content.ReadAsStreamAsync(cancellationToken);
        using var manifest = await JsonDocument.ParseAsync(manifestStream, cancellationToken: cancellationToken);

        var versionEntry = manifest.RootElement.GetProperty("versions").EnumerateArray()
            .FirstOrDefault(item => item.GetProperty("id").GetString() == version);
        if (versionEntry.ValueKind == JsonValueKind.Undefined)
            throw new InvalidOperationException($"Minecraft version {version} was not found in Mojang's release manifest.");

        var metadataUrl = versionEntry.GetProperty("url").GetString()
            ?? throw new InvalidOperationException("Mojang did not provide version metadata URL.");
        using var metadataResponse = await _http.GetAsync(metadataUrl, cancellationToken);
        metadataResponse.EnsureSuccessStatusCode();
        var metadataBytes = await metadataResponse.Content.ReadAsByteArrayAsync(cancellationToken);
        using var metadata = JsonDocument.Parse(metadataBytes);
        var root = metadata.RootElement;

        var versionDirectory = Path.Combine(gameDirectory, "versions", version);
        Directory.CreateDirectory(versionDirectory);
        await File.WriteAllBytesAsync(Path.Combine(versionDirectory, version + ".json"), metadataBytes, cancellationToken);

        progress?.Report("Downloading Minecraft client...");
        var clientUrl = root.GetProperty("downloads").GetProperty("client").GetProperty("url").GetString()
            ?? throw new InvalidOperationException("Mojang did not provide the Minecraft client download.");
        await DownloadFileAsync(clientUrl, Path.Combine(versionDirectory, version + ".jar"), cancellationToken, root.GetProperty("downloads").GetProperty("client").GetProperty("sha1").GetString());

        var librariesRoot = Path.Combine(gameDirectory, "libraries");
        var nativesRoot = Path.Combine(versionDirectory, "natives");
        Directory.CreateDirectory(librariesRoot);
        Directory.CreateDirectory(nativesRoot);

        if (root.TryGetProperty("libraries", out var libraries))
        {
            foreach (var library in libraries.EnumerateArray())
            {
                cancellationToken.ThrowIfCancellationRequested();
                if (!IsLibraryAllowed(library))
                    continue;

                if (!library.TryGetProperty("downloads", out var downloads))
                    continue;

                if (downloads.TryGetProperty("artifact", out var artifact))
                    await DownloadArtifactAsync(artifact, librariesRoot, cancellationToken);

                if (library.TryGetProperty("natives", out var natives) &&
                    natives.TryGetProperty("windows", out var windowsNative))
                {
                    var classifierName = windowsNative.GetString()?.Replace("${arch}", Environment.Is64BitProcess ? "64" : "32");
                    if (!string.IsNullOrWhiteSpace(classifierName) &&
                        downloads.TryGetProperty("classifiers", out var classifiers) &&
                        classifiers.TryGetProperty(classifierName, out var classifier))
                    {
                        var nativePath = await DownloadArtifactAsync(classifier, librariesRoot, cancellationToken);
                        if (nativePath is not null)
                            ExtractNativeArchive(nativePath, nativesRoot);
                    }
                }
            }
        }

        if (root.TryGetProperty("assetIndex", out var assetIndex))
        {
            var assetId = assetIndex.GetProperty("id").GetString()
                ?? throw new InvalidOperationException("Minecraft asset index has no ID.");
            var indexUrl = assetIndex.GetProperty("url").GetString()
                ?? throw new InvalidOperationException("Minecraft asset index has no URL.");
            var indexPath = Path.Combine(gameDirectory, "assets", "indexes", assetId + ".json");
            progress?.Report("Downloading Minecraft asset index...");
            await DownloadFileAsync(indexUrl, indexPath, cancellationToken, assetIndex.TryGetProperty("sha1", out var indexSha1) ? indexSha1.GetString() : null);

            using var indexDocument = JsonDocument.Parse(await File.ReadAllBytesAsync(indexPath, cancellationToken));
            var objects = indexDocument.RootElement.GetProperty("objects").EnumerateObject().ToArray();
            progress?.Report($"Downloading Minecraft assets ({objects.Length} files)...");

            var semaphore = new SemaphoreSlim(8);
            var tasks = objects.Select(async entry =>
            {
                var hash = entry.Value.GetProperty("hash").GetString();
                if (string.IsNullOrWhiteSpace(hash) || hash.Length < 2)
                    return;

                var objectPath = Path.Combine(gameDirectory, "assets", "objects", hash[..2], hash);
                await semaphore.WaitAsync(cancellationToken);
                try
                {
                    var url = $"https://resources.download.minecraft.net/{hash[..2]}/{hash}";
                    await DownloadFileAsync(url, objectPath, cancellationToken, hash);
                }
                finally
                {
                    semaphore.Release();
                }
            });
            await Task.WhenAll(tasks);
        }

        if (root.TryGetProperty("logging", out var logging) &&
            logging.TryGetProperty("client", out var clientLogging) &&
            clientLogging.TryGetProperty("file", out var logFile))
        {
            var logId = logFile.GetProperty("id").GetString();
            var logUrl = logFile.GetProperty("url").GetString();
            if (!string.IsNullOrWhiteSpace(logId) && !string.IsNullOrWhiteSpace(logUrl))
            {
                var logPath = Path.Combine(gameDirectory, "assets", "log_configs", logId);
                await DownloadFileAsync(logUrl, logPath, cancellationToken, logFile.TryGetProperty("sha1", out var logSha1) ? logSha1.GetString() : null);
            }
        }

        progress?.Report($"Minecraft {version} files installed successfully.");
    }

    private static bool IsLibraryAllowed(JsonElement library)
    {
        if (!library.TryGetProperty("rules", out var rules))
            return true;

        // Mojang rules are evaluated in order. The last matching rule wins.
        var allowed = false;
        foreach (var rule in rules.EnumerateArray())
        {
            if (!RuleMatches(rule))
                continue;

            allowed = rule.GetProperty("action").GetString() == "allow";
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
                !string.Equals(arch.GetString(), GetMinecraftArchitecture(), StringComparison.OrdinalIgnoreCase))
                return false;

            if (os.TryGetProperty("version", out var versionPattern))
            {
                var pattern = versionPattern.GetString();
                if (!string.IsNullOrWhiteSpace(pattern))
                {
                    try
                    {
                        if (!Regex.IsMatch(
                            Environment.OSVersion.Version.ToString(),
                            pattern,
                            RegexOptions.CultureInvariant,
                            TimeSpan.FromSeconds(1)))
                            return false;
                    }
                    catch (ArgumentException)
                    {
                        return false;
                    }
                    catch (RegexMatchTimeoutException)
                    {
                        return false;
                    }
                }
            }
        }

        // Launcher features are false unless a future launcher explicitly enables them.
        if (rule.TryGetProperty("features", out var features))
        {
            foreach (var feature in features.EnumerateObject())
            {
                var required = feature.Value.ValueKind == JsonValueKind.True;
                if (required)
                    return false;
            }
        }

        return true;
    }

    private static string GetMinecraftArchitecture()
    {
        return RuntimeInformation.OSArchitecture switch
        {
            Architecture.X86 => "x86",
            Architecture.X64 => "x86_64",
            Architecture.Arm64 => "arm64",
            Architecture.Arm => "arm",
            _ => "unknown"
        };
    }

    private async Task<string?> DownloadArtifactAsync(JsonElement artifact, string librariesRoot, CancellationToken cancellationToken)
    {
        var relativePath = artifact.GetProperty("path").GetString();
        var url = artifact.GetProperty("url").GetString();
        if (string.IsNullOrWhiteSpace(relativePath) || string.IsNullOrWhiteSpace(url))
            return null;

        var destination = Path.GetFullPath(Path.Combine(librariesRoot, relativePath.Replace('/', Path.DirectorySeparatorChar)));
        var root = Path.GetFullPath(librariesRoot) + Path.DirectorySeparatorChar;
        if (!destination.StartsWith(root, StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException("A library metadata path attempted to leave the libraries directory.");

        await DownloadFileAsync(url, destination, cancellationToken, artifact.TryGetProperty("sha1", out var sha1) ? sha1.GetString() : null);
        return destination;
    }

    private async Task DownloadFileAsync(string url, string destination, CancellationToken cancellationToken, string? expectedSha1 = null)
    {
        if (File.Exists(destination))
        {
            if (string.IsNullOrWhiteSpace(expectedSha1) || await HasValidSha1Async(destination, expectedSha1, cancellationToken))
                return;

            File.Delete(destination);
        }

        Directory.CreateDirectory(Path.GetDirectoryName(destination)!);
        var temporaryPath = destination + ".download";
        try
        {
            using var response = await _http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, cancellationToken);
            response.EnsureSuccessStatusCode();
            await using (var input = await response.Content.ReadAsStreamAsync(cancellationToken))
            await using (var output = new FileStream(temporaryPath, FileMode.Create, FileAccess.Write, FileShare.None, 81920, true))
                await input.CopyToAsync(output, cancellationToken);

            if (!string.IsNullOrWhiteSpace(expectedSha1) &&
                !await HasValidSha1Async(temporaryPath, expectedSha1, cancellationToken))
                throw new InvalidDataException($"Downloaded file failed SHA-1 verification: {Path.GetFileName(destination)}");

            File.Move(temporaryPath, destination, true);
        }
        finally
        {
            if (File.Exists(temporaryPath))
                File.Delete(temporaryPath);
        }
    }

    private static async Task<bool> HasValidSha1Async(string path, string expectedSha1, CancellationToken cancellationToken)
    {
        await using var stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read, 81920, true);
        var actualHash = await SHA1.HashDataAsync(stream, cancellationToken);
        return Convert.ToHexString(actualHash).Equals(expectedSha1, StringComparison.OrdinalIgnoreCase);
    }

    private static void ExtractNativeArchive(string archivePath, string destination)
    {
        using var archive = ZipFile.OpenRead(archivePath);
        foreach (var entry in archive.Entries)
        {
            if (string.IsNullOrEmpty(entry.Name) ||
                entry.FullName.StartsWith("META-INF/", StringComparison.OrdinalIgnoreCase))
                continue;

            var target = Path.GetFullPath(Path.Combine(destination, entry.FullName));
            var root = Path.GetFullPath(destination) + Path.DirectorySeparatorChar;
            if (!target.StartsWith(root, StringComparison.OrdinalIgnoreCase))
                continue;

            Directory.CreateDirectory(Path.GetDirectoryName(target)!);
            entry.ExtractToFile(target, true);
        }
    }
}
