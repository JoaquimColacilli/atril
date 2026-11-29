using System.Net;
using System.Text;
using System.Text.RegularExpressions;
using Atril.Core.Protocol;

namespace Atril.Server.Tests;

public sealed partial class PairingEndpointTests
{
    private static readonly Uri Pair = new("/v1/pair", UriKind.Relative);
    private static readonly Uri State = new("/v1/state", UriKind.Relative);

    [Fact]
    public async Task HelloAndHealthAnswerWithoutAToken()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        var hello = JsonText.Parse(await client.GetStringAsync(new Uri("/v1/hello", UriKind.Relative), TestContext.Current.CancellationToken));
        var health = JsonText.Parse(await client.GetStringAsync(new Uri("/v1/health", UriKind.Relative), TestContext.Current.CancellationToken));

        hello["protocol"]!.GetValue<int>().ShouldBe(1);
        hello["host"]!["id"]!.GetValue<string>().ShouldBe(ServerHarness.Host.Id);
        hello["pairing"]!["method"]!.GetValue<string>().ShouldBe("code");
        health["status"]!.GetValue<string>().ShouldBe("ok");
        health["hostTime"]!.GetValue<string>().ShouldBe("2026-11-29T18:00:00.000Z");
    }

    [Fact]
    public async Task CorrectCodeReturnsATokenThatOpensTheState()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();

        using var response = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);
        var body = JsonText.Parse(await response.Content.ReadAsStringAsync(TestContext.Current.CancellationToken));
        var token = body["token"]!.GetValue<string>();

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        TokenFormat().IsMatch(token).ShouldBeTrue();
        body["host"]!["name"]!.GetValue<string>().ShouldBe("Notebook Iglesia");
        using var authorized = server.Client(token: token);
        using var state = await authorized.GetAsync(State, TestContext.Current.CancellationToken);
        state.StatusCode.ShouldBe(HttpStatusCode.OK);
    }

    [Fact]
    public async Task CodeCannotBeUsedTwice()
    {
        await using var server = await ServerHarness.StartAsync();
        await server.PairAsync();
        using var client = server.Client();

        using var again = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(again, HttpStatusCode.Unauthorized, ProblemTypes.InvalidCode);
    }

    [Fact]
    public async Task ExpiredCodeIsRejected()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        server.Time.Advance(TimeSpan.FromMinutes(10));
        using var client = server.Client();

        using var response = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.InvalidCode);
    }

    [Fact]
    public async Task SixthAttemptAfterFiveFailuresIsThrottledUntilTheWindowPasses()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();
        for (var i = 0; i < 5; i++)
        {
            using var failure = await client.PostAsync(Pair, ServerHarness.PairBody("000000"), TestContext.Current.CancellationToken);
            failure.StatusCode.ShouldBe(HttpStatusCode.Unauthorized);
        }

        using var blocked = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);
        var problem = await ServerHarness.ProblemAsync(blocked, HttpStatusCode.TooManyRequests, ProblemTypes.TooManyAttempts);
        problem["retryAfterSeconds"]!.GetValue<int>().ShouldBe(300);
        blocked.Headers.RetryAfter!.Delta.ShouldBe(TimeSpan.FromSeconds(300));

        server.Time.Advance(TimeSpan.FromMinutes(5));
        server.Pairing.Issue();
        using var accepted = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);
        accepted.StatusCode.ShouldBe(HttpStatusCode.OK);
    }

    [Fact]
    public async Task MalformedBodyIsABadRequest()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();

        using var notJson = await client.PostAsync(Pair, new StringContent("{ nope"), TestContext.Current.CancellationToken);
        using var badDevice = await client.PostAsync(Pair, ServerHarness.PairBody("482913", deviceId: "not-a-uuid"), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(notJson, HttpStatusCode.BadRequest, ProblemTypes.BadRequest);
        await ServerHarness.ProblemAsync(badDevice, HttpStatusCode.BadRequest, ProblemTypes.BadRequest);
    }

    [Fact]
    public async Task PairingRequiresAJsonBody()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();
        using var json = ServerHarness.PairBody("482913");
        using var text = new StringContent(await json.ReadAsStringAsync(TestContext.Current.CancellationToken), Encoding.UTF8, "text/plain");

        using var response = await client.PostAsync(Pair, text, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.BadRequest, ProblemTypes.BadRequest);
        server.Pairing.TryConsume("482913").ShouldBeTrue();
    }

    [Fact]
    public async Task LongDeviceNamesAreTruncated()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client();

        using var response = await client.PostAsync(Pair, ServerHarness.PairBody("482913", name: new string('x', 80)), TestContext.Current.CancellationToken);

        response.StatusCode.ShouldBe(HttpStatusCode.OK);
        server.Devices.All.Single().Name.Length.ShouldBe(63);
    }

    [Fact]
    public async Task NewerClientProtocolIsIncompatible()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        client.DefaultRequestHeaders.Add(ProtocolVersion.HeaderName, "2");

        using var pair = await client.PostAsync(Pair, ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);
        using var events = await client.GetAsync(new Uri("/v1/events", UriKind.Relative), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(pair, HttpStatusCode.UpgradeRequired, ProblemTypes.IncompatibleProtocol);
        await ServerHarness.ProblemAsync(events, HttpStatusCode.UpgradeRequired, ProblemTypes.IncompatibleProtocol);
    }

    [GeneratedRegex("^atk_[A-Za-z0-9_-]{43}$")]
    private static partial Regex TokenFormat();
}
