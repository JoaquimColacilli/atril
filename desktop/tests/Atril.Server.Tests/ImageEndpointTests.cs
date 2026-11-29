using System.Net;
using System.Net.Http.Headers;
using Atril.Core.Protocol;

namespace Atril.Server.Tests;

public sealed class ImageEndpointTests
{
    private static readonly Uri Slide = new($"/v1/presentations/{ServerHarness.PresentationId}/slides/6.png", UriKind.Relative);
    private static readonly byte[] Png = [0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4];

    [Fact]
    public async Task MissingImageIsNotFoundAndRaisesItsPriority()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(Slide, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.NotFound, ProblemTypes.NotFound);
        server.Presentations.Priorities.ShouldContain((ServerHarness.PresentationId, 6));
    }

    [Fact]
    public async Task ReadyImageIsImmutableWithAnETag()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Presentations.Add(ServerHarness.PresentationId, 6, server.WriteFile("6.png", Png));
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(Slide, TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        response.Content.Headers.ContentType!.MediaType.ShouldBe("image/png");
        response.Headers.ETag.ShouldNotBeNull();
        var cache = response.Headers.CacheControl!;
        cache.Private.ShouldBeTrue();
        cache.MaxAge.ShouldBe(TimeSpan.FromSeconds(31536000));
        cache.Extensions.Select(extension => extension.Name).ShouldContain("immutable");
        (await response.Content.ReadAsByteArrayAsync(TestContext.Current.CancellationToken)).ShouldBe(Png);
    }

    [Fact]
    public async Task MatchingETagReturnsNotModified()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Presentations.Add(ServerHarness.PresentationId, 6, server.WriteFile("6.png", Png));
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var first = await client.GetAsync(Slide, TestContext.Current.CancellationToken);

        using var request = new HttpRequestMessage(HttpMethod.Get, Slide);
        request.Headers.IfNoneMatch.Add(first.Headers.ETag!);
        using var second = await client.SendAsync(request, TestContext.Current.CancellationToken);

        second.StatusCode.ShouldBe(HttpStatusCode.NotModified);
    }

    [Theory]
    [InlineData("/v1/presentations/p_xyz/slides/6.png")]
    [InlineData("/v1/presentations/p_8f2a6c1d9e4b7a30/slides/0.png")]
    [InlineData("/v1/presentations/p_8f2a6c1d9e4b7a30/slides/x.png")]
    public async Task InvalidIdOrIndexIsNotFound(string path)
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var response = await client.GetAsync(new Uri(path, UriKind.Relative), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.NotFound, ProblemTypes.NotFound);
        server.Presentations.Priorities.ShouldBeEmpty();
    }

    [Fact]
    public async Task ImagesNeedAToken()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Presentations.Add(ServerHarness.PresentationId, 6, server.WriteFile("6.png", Png));
        using var client = server.Client();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", "atk_short");

        using var response = await client.GetAsync(Slide, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }
}
