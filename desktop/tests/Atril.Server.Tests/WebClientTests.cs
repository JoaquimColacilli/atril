using System.Net;
using System.Text.Json.Nodes;
using Atril.Core.Protocol;

namespace Atril.Server.Tests;

public sealed class WebClientTests
{
    private const string Cookie = "atril_token";
    private const string WebDevice = "4c7e2a91-0b3d-4f6a-9e21-7d5c8b3a1f60";

    [Fact]
    public async Task TheWebClientCannotBeFramedOrSniffed()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri("/", UriKind.Relative), TestContext.Current.CancellationToken);

        response.Headers.TryGetValues("X-Content-Type-Options", out var sniffing).ShouldBeTrue();
        sniffing.Single().ShouldBe("nosniff");
        response.Headers.TryGetValues("X-Frame-Options", out var framing).ShouldBeTrue();
        framing.Single().ShouldBe("DENY");
    }

    [Fact]
    public async Task TheWebClientIsServedWithoutTokenAndRevalidated()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri("/", UriKind.Relative), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        response.Content.Headers.ContentType!.MediaType.ShouldBe("text/html");
        response.Headers.CacheControl!.NoCache.ShouldBeTrue();
        (await response.Content.ReadAsStringAsync(TestContext.Current.CancellationToken)).ShouldContain(ServerHarness.IndexMarker);
    }

    [Fact]
    public async Task HashedAssetsAreCachedForAYear()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri(ServerHarness.HashedAsset, UriKind.Relative), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        var cache = response.Headers.CacheControl!;
        cache.Public.ShouldBeTrue();
        cache.MaxAge.ShouldBe(TimeSpan.FromSeconds(31536000));
        cache.Extensions.Select(extension => extension.Name).ShouldContain("immutable");
    }

    [Fact]
    public async Task TheManifestIsRevalidated()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri("/manifest.webmanifest", UriKind.Relative), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        response.Headers.CacheControl!.NoCache.ShouldBeTrue();
    }

    [Fact]
    public async Task StaticFilesStayInsideTheLocalNetwork()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client(remote: "8.8.8.8");

        using var response = await client.GetAsync(new Uri("/", UriKind.Relative), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Forbidden, ProblemTypes.ForbiddenNetwork);
    }

    [Fact]
    public async Task HealthAllowsReadsFromAnotherOrigin()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri("/v1/health", UriKind.Relative), TestContext.Current.CancellationToken);

        response.Headers.GetValues("Access-Control-Allow-Origin").ShouldBe(["*"]);
    }

    [Fact]
    public async Task PairingFromTheWebSetsAServerCookie()
    {
        await using var server = await ServerHarness.StartAsync();

        var cookie = await PairWebAsync(server);

        cookie.ShouldStartWith($"{Cookie}=");
        var attributes = cookie.ToLowerInvariant();
        attributes.ShouldContain("httponly");
        attributes.ShouldContain("samesite=strict");
        attributes.ShouldContain("path=/");
        attributes.ShouldContain("max-age=34560000");
        attributes.ShouldNotContain("secure");
    }

    [Fact]
    public async Task PairingFromAndroidSetsNoCookie()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();

        using var response = await client.PostAsync(new Uri("/v1/pair", UriKind.Relative), ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);

        response.EnsureSuccessStatusCode();
        response.Headers.Contains("Set-Cookie").ShouldBeFalse();
    }

    [Fact]
    public async Task TheCookieAuthenticatesTheState()
    {
        await using var server = await ServerHarness.StartAsync();
        var cookie = await PairWebAsync(server);
        using var client = server.Client();

        using var response = await client.SendAsync(WithCookie(HttpMethod.Get, "/v1/state", cookie), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
    }

    [Fact]
    public async Task WithoutCookieOrTokenTheStateIsRefused()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var response = await client.GetAsync(new Uri("/v1/state", UriKind.Relative), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    [Fact]
    public async Task ARevokedCookieIsRefused()
    {
        await using var server = await ServerHarness.StartAsync();
        var cookie = await PairWebAsync(server);
        server.Devices.Remove(WebDevice);
        using var client = server.Client();

        using var response = await client.SendAsync(WithCookie(HttpMethod.Get, "/v1/state", cookie), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    [Fact]
    public async Task UnpairingFromTheWebDeletesTheCookie()
    {
        await using var server = await ServerHarness.StartAsync();
        var cookie = await PairWebAsync(server);
        using var client = server.Client();

        using var response = await client.SendAsync(WithCookie(HttpMethod.Delete, "/v1/devices/self", cookie), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.NoContent);
        response.Headers.GetValues("Set-Cookie").Single().ShouldStartWith($"{Cookie}=;");
    }

    [Theory]
    [InlineData("http://evil.example")]
    [InlineData("http://localhost:47900")]
    [InlineData("null")]
    public async Task AForeignOriginCannotPair(string origin)
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();
        using var request = new HttpRequestMessage(HttpMethod.Post, new Uri("/v1/pair", UriKind.Relative))
        {
            Content = ServerHarness.PairBody("482913", platform: "web"),
        };
        request.Headers.Add("Origin", origin);

        using var response = await client.SendAsync(request, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Forbidden, ProblemTypes.ForbiddenOrigin);
    }

    [Fact]
    public async Task AForeignOriginCannotUnpair()
    {
        await using var server = await ServerHarness.StartAsync();
        var cookie = await PairWebAsync(server);
        using var client = server.Client();
        using var request = WithCookie(HttpMethod.Delete, "/v1/devices/self", cookie);
        request.Headers.Add("Origin", "http://evil.example");

        using var response = await client.SendAsync(request, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Forbidden, ProblemTypes.ForbiddenOrigin);
        server.Devices.FindByToken(cookie.Split(';')[0][(Cookie.Length + 1)..]).ShouldNotBeNull();
    }

    private static async Task<string> PairWebAsync(ServerHarness server)
    {
        server.Pairing.Issue();
        using var client = server.Client();
        using var request = new HttpRequestMessage(HttpMethod.Post, new Uri("/v1/pair", UriKind.Relative))
        {
            Content = ServerHarness.PairBody("482913", WebDevice, "iPad de Safari", "web"),
        };
        request.Headers.Add("Origin", "http://localhost");

        using var response = await client.SendAsync(request, TestContext.Current.CancellationToken);

        response.EnsureSuccessStatusCode();
        JsonNode.Parse(await response.Content.ReadAsStringAsync(TestContext.Current.CancellationToken))!["token"].ShouldNotBeNull();
        return response.Headers.GetValues("Set-Cookie").Single();
    }

    private static HttpRequestMessage WithCookie(HttpMethod method, string path, string setCookie)
    {
        var request = new HttpRequestMessage(method, new Uri(path, UriKind.Relative));
        request.Headers.Add("Cookie", setCookie.Split(';')[0]);
        return request;
    }
}
