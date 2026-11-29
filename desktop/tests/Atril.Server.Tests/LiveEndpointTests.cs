using System.Net;
using System.Net.Http.Headers;
using Atril.Core.Live;
using Atril.Core.Protocol;

namespace Atril.Server.Tests;

public sealed class LiveEndpointTests
{
    private static readonly byte[] Jpeg = [0xFF, 0xD8, 0xFF, 0xE0, 1, 2, 3, 0xFF, 0xD9];

    [Fact]
    public async Task ACaptureIsImmutableWithAnETag()
    {
        await using var server = await ServerHarness.StartAsync();
        var capture = server.Live.Add(Jpeg, LiveCaptures.Jpeg);
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(Live(capture.Path), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        response.Content.Headers.ContentType!.MediaType.ShouldBe("image/jpeg");
        response.Headers.ETag.ShouldNotBeNull();
        var cache = response.Headers.CacheControl!;
        cache.Private.ShouldBeTrue();
        cache.MaxAge.ShouldBe(TimeSpan.FromSeconds(31536000));
        cache.Extensions.Select(extension => extension.Name).ShouldContain("immutable");
        (await response.Content.ReadAsByteArrayAsync(TestContext.Current.CancellationToken)).ShouldBe(Jpeg);
    }

    [Fact]
    public async Task MatchingETagReturnsNotModified()
    {
        await using var server = await ServerHarness.StartAsync();
        var capture = server.Live.Add(Jpeg, LiveCaptures.Jpeg);
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var first = await client.GetAsync(Live(capture.Path), TestContext.Current.CancellationToken);

        using var request = new HttpRequestMessage(HttpMethod.Get, Live(capture.Path));
        request.Headers.IfNoneMatch.Add(first.Headers.ETag!);
        using var second = await client.SendAsync(request, TestContext.Current.CancellationToken);

        second.StatusCode.ShouldBe(HttpStatusCode.NotModified);
    }

    [Fact]
    public async Task ACaptureThatIsNoLongerKeptIsNotFound()
    {
        await using var server = await ServerHarness.StartAsync();
        var expired = server.Live.Add(Jpeg, LiveCaptures.Jpeg);
        for (var index = 0; index < LiveCaptures.Kept; index++)
        {
            server.Live.Add(Jpeg, LiveCaptures.Jpeg);
        }

        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(Live(expired.Path), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.NotFound, ProblemTypes.NotFound);
    }

    [Theory]
    [InlineData("/v1/live/xyz.jpg")]
    [InlineData("/v1/live/c_0123456789abcdef.png")]
    public async Task UnknownCapturesAreNotFound(string path)
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(Live(path), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.NotFound, ProblemTypes.NotFound);
    }

    [Fact]
    public async Task CapturesNeedAToken()
    {
        await using var server = await ServerHarness.StartAsync();
        var capture = server.Live.Add(Jpeg, LiveCaptures.Jpeg);
        using var client = server.Client();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", "atk_short");

        using var response = await client.GetAsync(Live(capture.Path), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    private static Uri Live(string path) => new(path, UriKind.Relative);
}
