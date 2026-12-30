using System.IO;
using System.Net.Http;
using System.Text.Json;

namespace VexClient.Launcher;

public sealed record ModrinthProject(
    string ProjectId,
    string Slug,
    string Title,
    string Description,
    string IconUrl,
    long Downloads);

public sealed class ModrinthService
{
    private readonly HttpClient _http;

    public ModrinthService(HttpClient http) => _http = http;

    public async Task<IReadOnlyList<ModrinthProject>> SearchFabricModsAsync(
        string query, string gameVersion, CancellationToken cancellationToken = default)
    {
        if (gameVersion != "1.21.11")
            throw new InvalidOperationException("The Vex Modrinth catalog is currently available only for Minecraft 1.21.11.");

        var facets = Uri.EscapeDataString("[[\"project_type:mod\"],[\"versions:1.21.11\"],[\"categories:fabric\"]]");
        var encodedQuery = Uri.EscapeDataString(query.Trim());
        var url = $"https://api.modrinth.com/v2/search?query={encodedQuery}&facets={facets}&limit=30&index=relevance";

        using var request = new HttpRequestMessage(HttpMethod.Get, url);
        request.Headers.UserAgent.ParseAdd("VexClient/1.0.0 (https://github.com/andrzejewskilukasz2000-rgb/Vexclienttt)");
        using var response = await _http.SendAsync(request, cancellationToken);
        response.EnsureSuccessStatusCode();

        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var document = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var projects = new List<ModrinthProject>();

        foreach (var hit in document.RootElement.GetProperty("hits").EnumerateArray())
        {
            projects.Add(new ModrinthProject(
                hit.GetProperty("project_id").GetString() ?? string.Empty,
                hit.GetProperty("slug").GetString() ?? string.Empty,
                hit.GetProperty("title").GetString() ?? "Untitled mod",
                hit.TryGetProperty("description", out var description) ? description.GetString() ?? string.Empty : string.Empty,
                hit.TryGetProperty("icon_url", out var icon) ? icon.GetString() ?? string.Empty : string.Empty,
                hit.TryGetProperty("downloads", out var downloads) ? downloads.GetInt64() : 0));
        }

        return projects;
    }


    public async Task<IReadOnlyList<string>> InstallVexPerformancePackAsync(
        string gameDirectory, string gameVersion, bool includeMotionBlur = false,
        CancellationToken cancellationToken = default, bool motionBlurOnly = false)
    {
        if (gameVersion != "1.21.11")
            throw new InvalidOperationException("The Vex performance pack is available only for Minecraft 1.21.11.");

        // Sodium replaces the chunk renderer; the other projects optimize game logic,
        // memory use, GUI rendering and visibility. Motion blur stays optional.
        var slugs = motionBlurOnly
            ? new List<string> { "natural-motion-blur" }
            : new List<string>
            {
                "fabric-api",
                "sodium",
                "lithium",
                "ferrite-core",
                "immediatelyfast",
                "entityculling"
            };
        if (includeMotionBlur && !motionBlurOnly)
            slugs.Add("natural-motion-blur");

        var installed = new List<string>();
        foreach (var slug in slugs)
        {
            cancellationToken.ThrowIfCancellationRequested();
            using var request = new HttpRequestMessage(HttpMethod.Get,
                $"https://api.modrinth.com/v2/project/{Uri.EscapeDataString(slug)}");
            request.Headers.UserAgent.ParseAdd("VexClient/1.0.0 (https://github.com/andrzejewskilukasz2000-rgb/Vexclienttt)");
            using var response = await _http.SendAsync(request, cancellationToken);
            response.EnsureSuccessStatusCode();

            await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
            using var document = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
            var project = document.RootElement;
            var model = new ModrinthProject(
                project.GetProperty("id").GetString() ?? throw new InvalidDataException($"Modrinth did not return an ID for {slug}."),
                slug,
                project.TryGetProperty("title", out var title) ? title.GetString() ?? slug : slug,
                project.TryGetProperty("description", out var description) ? description.GetString() ?? string.Empty : string.Empty,
                project.TryGetProperty("icon_url", out var icon) ? icon.GetString() ?? string.Empty : string.Empty,
                project.TryGetProperty("downloads", out var downloads) ? downloads.GetInt64() : 0);

            var path = await InstallLatestFabricModAsync(model, gameDirectory, gameVersion, cancellationToken);
            installed.Add(Path.GetFileName(path));
        }

        return installed;
    }


    public async Task<string> InstallVexClientModAsync(
        string gameDirectory, string gameVersion, CancellationToken cancellationToken = default)
    {
        if (gameVersion != "1.21.11")
            throw new InvalidOperationException("The VEX Client visual mod is available only for Minecraft 1.21.11.");

        const string downloadUrl = "https://github.com/andrzejewskilukasz2000-rgb/Vexclienttt/releases/download/vex-mod-latest/vex-client-1.1.0.jar";
        using var request = new HttpRequestMessage(HttpMethod.Get, downloadUrl);
        request.Headers.UserAgent.ParseAdd("VexClient/1.0.0 (https://github.com/andrzejewskilukasz2000-rgb/Vexclienttt)");
        using var response = await _http.SendAsync(request, HttpCompletionOption.ResponseHeadersRead, cancellationToken);
        if (response.StatusCode == System.Net.HttpStatusCode.NotFound)
            throw new InvalidOperationException("The VEX visual mod has not been published yet. Run the 'Build Vex Minecraft Mod' workflow in GitHub Actions first.");
        response.EnsureSuccessStatusCode();

        var modsDirectory = Path.Combine(gameDirectory, "mods");
        Directory.CreateDirectory(modsDirectory);
        var destination = Path.Combine(modsDirectory, "vex-client-1.1.0.jar");
        var temporary = destination + ".download";
        try
        {
            await using (var input = await response.Content.ReadAsStreamAsync(cancellationToken))
            await using (var output = new FileStream(temporary, FileMode.Create, FileAccess.Write, FileShare.None, 81920, true))
                await input.CopyToAsync(output, cancellationToken);

            var info = new FileInfo(temporary);
            if (info.Length < 4)
                throw new InvalidDataException("The downloaded VEX mod file is empty or incomplete.");

            await using (var check = File.OpenRead(temporary))
            {
                var signature = new byte[2];
                if (await check.ReadAsync(signature, cancellationToken) != 2 || signature[0] != 0x50 || signature[1] != 0x4B)
                    throw new InvalidDataException("The downloaded VEX mod is not a valid JAR archive.");
            }

            File.Move(temporary, destination, true);
            return destination;
        }
        finally
        {
            if (File.Exists(temporary))
                File.Delete(temporary);
        }
    }

    public async Task<string> InstallLatestFabricModAsync(
        ModrinthProject project, string gameDirectory, string gameVersion,
        CancellationToken cancellationToken = default)
    {
        if (gameVersion != "1.21.11")
            throw new InvalidOperationException("Mods can only be installed into the Vex 1.21.11 profile.");

        if (string.IsNullOrWhiteSpace(project.ProjectId) ||
            project.ProjectId.Any(ch => !char.IsLetterOrDigit(ch)))
            throw new InvalidDataException("Modrinth returned an invalid project identifier.");

        var versionsUrl = $"https://api.modrinth.com/v2/project/{Uri.EscapeDataString(project.ProjectId)}/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D";
        using var request = new HttpRequestMessage(HttpMethod.Get, versionsUrl);
        request.Headers.UserAgent.ParseAdd("VexClient/1.0.0 (https://github.com/andrzejewskilukasz2000-rgb/Vexclienttt)");
        using var response = await _http.SendAsync(request, cancellationToken);
        response.EnsureSuccessStatusCode();

        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var document = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var version = document.RootElement.EnumerateArray()
            .OrderByDescending(item => item.TryGetProperty("date_published", out var date) ? date.GetString() : string.Empty)
            .FirstOrDefault();

        if (version.ValueKind == JsonValueKind.Undefined ||
            !version.TryGetProperty("files", out var files) ||
            files.GetArrayLength() == 0)
            throw new InvalidOperationException("No Fabric-compatible release was found for this mod and Minecraft 1.21.11.");

        var file = files.EnumerateArray().FirstOrDefault(item =>
            item.TryGetProperty("primary", out var primary) && primary.ValueKind == JsonValueKind.True);
        if (file.ValueKind == JsonValueKind.Undefined)
            file = files[0];

        var downloadUrl = file.GetProperty("url").GetString()
            ?? throw new InvalidDataException("Modrinth did not provide a download URL.");
        if (!Uri.TryCreate(downloadUrl, UriKind.Absolute, out var uri) ||
            uri.Scheme != Uri.UriSchemeHttps ||
            !(uri.Host.Equals("modrinth.com", StringComparison.OrdinalIgnoreCase) ||
              uri.Host.EndsWith(".modrinth.com", StringComparison.OrdinalIgnoreCase)))
            throw new InvalidDataException("The mod download URL was not a trusted HTTPS Modrinth address.");

        var fileName = file.GetProperty("filename").GetString();
        if (string.IsNullOrWhiteSpace(fileName) ||
            !fileName.EndsWith(".jar", StringComparison.OrdinalIgnoreCase) ||
            fileName.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0 ||
            fileName.Contains('/') || fileName.Contains('\\'))
            throw new InvalidDataException("Modrinth returned an invalid mod file name.");

        var modsDirectory = Path.Combine(gameDirectory, "mods");
        Directory.CreateDirectory(modsDirectory);
        var destination = Path.GetFullPath(Path.Combine(modsDirectory, fileName));
        var root = Path.GetFullPath(modsDirectory) + Path.DirectorySeparatorChar;
        if (!destination.StartsWith(root, StringComparison.OrdinalIgnoreCase))
            throw new InvalidDataException("The mod file path is outside the mods directory.");

        using var download = await _http.GetAsync(uri, HttpCompletionOption.ResponseHeadersRead, cancellationToken);
        download.EnsureSuccessStatusCode();
        await using var input = await download.Content.ReadAsStreamAsync(cancellationToken);
        await using var output = new FileStream(destination, FileMode.Create, FileAccess.Write, FileShare.None, 81920, true);
        await input.CopyToAsync(output, cancellationToken);

        return destination;
    }
}
