using System.Net;
using Atril.Core.Protocol;
using Atril.Core.Security;

namespace Atril.Server.Tests;

public sealed class AccessEndpointTests
{
    private static readonly Uri State = new("/v1/state", UriKind.Relative);

    [Theory]
    [InlineData(null)]
    [InlineData("atk_short")]
    [InlineData("Basic dXNlcjpwYXNz")]
    public async Task StateRequiresAValidToken(string? token)
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();
        if (token is not null)
        {
            client.DefaultRequestHeaders.TryAddWithoutValidation("Authorization", token.StartsWith("Basic", StringComparison.Ordinal) ? token : $"Bearer {token}");
        }

        using var response = await client.GetAsync(State, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    [Fact]
    public async Task UnknownWellFormedTokenIsUnauthorized()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client(token: AccessToken.Create());

        using var response = await client.GetAsync(State, TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    [Fact]
    public async Task UnpairingItselfReturnsNoContentAndRevokesTheToken()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);

        using var unpair = await client.DeleteAsync(new Uri("/v1/devices/self", UriKind.Relative), TestContext.Current.CancellationToken);
        using var after = await client.GetAsync(State, TestContext.Current.CancellationToken);

        unpair.StatusCode.ShouldBe(HttpStatusCode.NoContent);
        await ServerHarness.ProblemAsync(after, HttpStatusCode.Unauthorized, ProblemTypes.Unauthorized);
    }

    [Theory]
    [InlineData("/v1/hello")]
    [InlineData("/v1/health")]
    [InlineData("/v1/state")]
    [InlineData("/v1/events")]
    public async Task PublicAddressesAreRejectedEverywhere(string path)
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client(remote: "8.8.8.8");

        using var response = await client.GetAsync(new Uri(path, UriKind.Relative), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Forbidden, ProblemTypes.ForbiddenNetwork);
    }

    [Fact]
    public async Task PairingFromAPublicAddressIsRejected()
    {
        await using var server = await ServerHarness.StartAsync();
        server.Pairing.Issue();
        using var client = server.Client(remote: "8.8.8.8");

        using var response = await client.PostAsync(new Uri("/v1/pair", UriKind.Relative), ServerHarness.PairBody("482913"), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(response, HttpStatusCode.Forbidden, ProblemTypes.ForbiddenNetwork);
    }

    [Fact]
    public async Task UnknownRoutesAndMethodsAnswerWithProblems()
    {
        await using var server = await ServerHarness.StartAsync();
        using var client = server.Client();

        using var missing = await client.GetAsync(new Uri("/v1/nothing", UriKind.Relative), TestContext.Current.CancellationToken);
        using var wrongMethod = await client.PostAsync(new Uri("/v1/hello", UriKind.Relative), new StringContent(string.Empty), TestContext.Current.CancellationToken);

        await ServerHarness.ProblemAsync(missing, HttpStatusCode.NotFound, ProblemTypes.NotFound);
        await ServerHarness.ProblemAsync(wrongMethod, HttpStatusCode.NotFound, ProblemTypes.NotFound);
    }
}
