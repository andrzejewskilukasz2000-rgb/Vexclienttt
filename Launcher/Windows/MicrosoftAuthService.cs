using System.IO;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;
using Microsoft.Identity.Client;

namespace VexClient.Launcher;

public sealed class MicrosoftAuthService
{
    // Public application ID from the user's Microsoft Entra app registration.
    private const string ClientId = "570b2338-cd05-4f5d-98a2-94122d49c808";
    private const string Authority = "https://login.microsoftonline.com/consumers";
    private static readonly string[] Scopes = ["XboxLive.signin"];
    private static readonly HttpClient Http = new() { Timeout = TimeSpan.FromSeconds(30) };

    private readonly IPublicClientApplication _msal =
        PublicClientApplicationBuilder.Create(ClientId)
            .WithAuthority(Authority)
            .WithDefaultRedirectUri()
            .Build();

    public async Task<MinecraftAccount> SignInAsync(
        IntPtr parentWindowHandle,
        CancellationToken cancellationToken = default)
    {
        // Use the system browser and localhost redirect instead of device codes.
        // This avoids the code-entry failure while keeping authentication inside MSAL.
        var microsoftResult = await _msal.AcquireTokenInteractive(Scopes)
            .WithParentActivityOrWindow(parentWindowHandle)
            .ExecuteAsync(cancellationToken);
        var xbox = await AuthenticateXboxAsync(microsoftResult.AccessToken, cancellationToken);

        var xsts = await AuthorizeXstsAsync(xbox.Token, cancellationToken);

        var minecraftToken = await LoginMinecraftAsync(xsts.UserHash, xsts.Token, cancellationToken);

        await VerifyOwnershipAsync(minecraftToken, cancellationToken);

        var profile = await GetMinecraftProfileAsync(minecraftToken, cancellationToken);

        return new MinecraftAccount(
            profile.Name,
            profile.Id,
            minecraftToken,
            ClientId,
            xsts.XboxUserId);
    }

    private static async Task<XboxToken> AuthenticateXboxAsync(
        string microsoftAccessToken,
        CancellationToken cancellationToken)
    {
        var body = new
        {
            Properties = new
            {
                AuthMethod = "RPS",
                SiteName = "user.auth.xboxlive.com",
                RpsTicket = "d=" + microsoftAccessToken
            },
            RelyingParty = "http://auth.xboxlive.com",
            TokenType = "JWT"
        };

        using var response = await PostJsonAsync(
            "https://user.auth.xboxlive.com/user/authenticate", body, cancellationToken,
            "Xbox sign-in");
        using var json = await ReadJsonAsync(response, cancellationToken, "Xbox sign-in");

        return new XboxToken(
            RequiredString(json.RootElement, "Token"),
            RequiredString(json.RootElement.GetProperty("DisplayClaims").GetProperty("xui")[0], "uhs"));
    }

    private static async Task<XstsToken> AuthorizeXstsAsync(
        string xboxToken,
        CancellationToken cancellationToken)
    {
        var body = new
        {
            Properties = new
            {
                SandboxId = "RETAIL",
                UserTokens = new[] { xboxToken }
            },
            RelyingParty = "rp://api.minecraftservices.com/",
            TokenType = "JWT"
        };

        using var response = await PostJsonAsync(
            "https://xsts.auth.xboxlive.com/xsts/authorize", body, cancellationToken,
            "Xbox security verification");

        if (!response.IsSuccessStatusCode)
            await ThrowServiceErrorAsync(response, "Xbox account verification", cancellationToken);

        using var json = await ReadJsonAsync(response, cancellationToken, "Xbox security verification");
        var claims = json.RootElement.GetProperty("DisplayClaims").GetProperty("xui")[0];

        return new XstsToken(
            RequiredString(json.RootElement, "Token"),
            RequiredString(claims, "uhs"),
            claims.TryGetProperty("xid", out var xid) ? xid.GetString() : null);
    }

    private static async Task<string> LoginMinecraftAsync(
        string userHash,
        string xstsToken,
        CancellationToken cancellationToken)
    {
        var body = new
        {
            identityToken = $"XBL3.0 x={userHash};{xstsToken}"
        };

        using var response = await PostJsonAsync(
            "https://api.minecraftservices.com/authentication/login_with_xbox", body, cancellationToken,
            "Minecraft token exchange");
        using var json = await ReadJsonAsync(response, cancellationToken, "Minecraft token exchange");
        return RequiredString(json.RootElement, "access_token");
    }

    private static async Task VerifyOwnershipAsync(
        string minecraftToken,
        CancellationToken cancellationToken)
    {
        using var request = new HttpRequestMessage(
            HttpMethod.Get, "https://api.minecraftservices.com/entitlements/mcstore");
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", minecraftToken);

        using var response = await Http.SendAsync(request, cancellationToken);
        using var json = await ReadJsonAsync(response, cancellationToken, "Minecraft ownership check");

        var ownsJava = json.RootElement.TryGetProperty("items", out var items) &&
            items.ValueKind == JsonValueKind.Array &&
            items.EnumerateArray().Any(item =>
                item.TryGetProperty("name", out var name) &&
                name.GetString() is "game_minecraft" or "product_minecraft");

        if (!ownsJava)
            throw new InvalidOperationException(
                "This Microsoft account does not show a Minecraft Java Edition entitlement. Sign in with the account that owns the game.");
    }

    private static async Task<MinecraftProfile> GetMinecraftProfileAsync(
        string minecraftToken,
        CancellationToken cancellationToken)
    {
        using var request = new HttpRequestMessage(
            HttpMethod.Get, "https://api.minecraftservices.com/minecraft/profile");
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", minecraftToken);

        using var response = await Http.SendAsync(request, cancellationToken);
        using var json = await ReadJsonAsync(response, cancellationToken, "Minecraft profile lookup");

        return new MinecraftProfile(
            RequiredString(json.RootElement, "name"),
            RequiredString(json.RootElement, "id"));
    }

    private static async Task<HttpResponseMessage> PostJsonAsync(
        string url,
        object body,
        CancellationToken cancellationToken,
        string operation)
    {
        var content = new StringContent(
            JsonSerializer.Serialize(body), Encoding.UTF8, "application/json");

        try
        {
            var response = await Http.PostAsync(url, content, cancellationToken);
            if (!response.IsSuccessStatusCode && !url.Contains("xsts.auth.xboxlive.com", StringComparison.Ordinal))
                await ThrowServiceErrorAsync(response, operation, cancellationToken);
            return response;
        }
        finally
        {
            content.Dispose();
        }
    }

    private static async Task<JsonDocument> ReadJsonAsync(
        HttpResponseMessage response,
        CancellationToken cancellationToken,
        string operation = "Account authentication")
    {
        if (!response.IsSuccessStatusCode)
            await ThrowServiceErrorAsync(response, operation, cancellationToken);

        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        return await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
    }

    private static async Task ThrowServiceErrorAsync(
        HttpResponseMessage response,
        string operation,
        CancellationToken cancellationToken)
    {
        var body = await response.Content.ReadAsStringAsync(cancellationToken);
        var host = response.RequestMessage?.RequestUri?.Host ?? "unknown service";
        var detail = "The service rejected the request.";
        try
        {
            using var error = JsonDocument.Parse(body);
            var root = error.RootElement;
            if (root.TryGetProperty("Message", out var message))
                detail = message.GetString() ?? detail;
            else if (root.TryGetProperty("error_description", out var description))
                detail = description.GetString() ?? detail;
            else if (root.TryGetProperty("XErr", out var xerr))
            {
                var code = xerr.GetInt64();
                detail = code switch
                {
                    2148916233 => "This Microsoft account does not have an Xbox profile.",
                    2148916238 => "Xbox requires this child account to be correctly connected to a family account. Ask a parent or guardian to review the family settings.",
                    2148916235 => "Xbox services are not available for this account's region.",
                    _ => $"Xbox account verification returned code {code}."
                };
            }
            else if (root.TryGetProperty("error", out var errorName))
                detail = errorName.GetString() ?? detail;
            else if (root.TryGetProperty("errorMessage", out var errorMessage))
                detail = errorMessage.GetString() ?? detail;
        }
        catch (JsonException)
        {
            // Do not display raw response bodies because they can contain sensitive diagnostic data.
        }

        throw new InvalidOperationException($"{operation} failed at {host}: {detail} (HTTP {(int)response.StatusCode}).");
    }

    private static string RequiredString(JsonElement element, string property)
    {
        if (!element.TryGetProperty(property, out var value) ||
            string.IsNullOrWhiteSpace(value.GetString()))
            throw new InvalidDataException($"The authentication response did not contain {property}.");
        return value.GetString()!;
    }

    private sealed record XboxToken(string Token, string UserHash);
    private sealed record XstsToken(string Token, string UserHash, string? XboxUserId);
    private sealed record MinecraftProfile(string Name, string Id);
}
