namespace Atril.Server.Tests;

public sealed class EventsEndpointTests
{
    private static readonly Uri Events = new("/v1/events", UriKind.Relative);
    private static readonly TimeSpan Patience = TimeSpan.FromSeconds(10);

    [Fact]
    public async Task FirstEventIsTheCurrentSnapshotWithRetry()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var stream = await OpenAsync(client);

        var first = await NextAsync(stream);

        first.Event.ShouldBe("state");
        first.Retry.ShouldBe("2000");
        first.Id.ShouldBe(server.State.Current.Revision.ToString(System.Globalization.CultureInfo.InvariantCulture));
        JsonText.Snapshot(first.Data!).Revision.ShouldBe(server.State.Current.Revision);
    }

    [Fact]
    public async Task ChangeProducesTheNextRevision()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var stream = await OpenAsync(client);
        var first = JsonText.Snapshot((await NextAsync(stream)).Data!);

        server.Publish("Domingo 30 de noviembre");
        var next = await NextAsync(stream);

        next.Event.ShouldBe("state");
        var snapshot = JsonText.Snapshot(next.Data!);
        snapshot.Revision.ShouldBe(first.Revision + 1);
        snapshot.Presentation!.Title.ShouldBe("Domingo 30 de noviembre");
    }

    [Fact]
    public async Task FifteenSecondsWithoutChangesProduceAPing()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var stream = await OpenAsync(client);
        await NextAsync(stream);

        var ping = stream.NextAsync(TestContext.Current.CancellationToken);
        var deadline = DateTime.UtcNow + Patience;
        while (!ping.IsCompleted && DateTime.UtcNow < deadline)
        {
            server.Time.Advance(TimeSpan.FromSeconds(1));
            await Task.Delay(20, TestContext.Current.CancellationToken);
        }

        var frame = (await ping.WaitAsync(Patience, TestContext.Current.CancellationToken))!;
        frame.Event.ShouldBe("ping");
        frame.Data.ShouldBe("{}");
    }

    [Fact]
    public async Task AClientThatDoesNotReadDoesNotDelayAnother()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var idleClient = server.Client(token: token);
        using var idle = await OpenAsync(idleClient);
        using var client = server.Client(token: token);
        using var stream = await OpenAsync(client);
        await NextAsync(stream);

        for (var i = 0; i < 20; i++)
        {
            server.Publish($"Cambio {i}");
        }

        var expected = server.State.Current.Revision;
        long seen = 0;
        while (seen < expected)
        {
            seen = JsonText.Snapshot((await NextAsync(stream)).Data!).Revision;
        }

        seen.ShouldBe(expected);
    }

    [Fact]
    public async Task UnpairingTheDeviceEndsItsOpenStream()
    {
        await using var server = await ServerHarness.StartAsync();
        var token = await server.PairAsync();
        using var client = server.Client(token: token);
        using var stream = await OpenAsync(client);
        await NextAsync(stream);

        server.Devices.Remove(ServerHarness.DeviceId);

        var end = await stream.NextAsync(TestContext.Current.CancellationToken).WaitAsync(TimeSpan.FromSeconds(1), TestContext.Current.CancellationToken);
        end.ShouldBeNull();
        server.Connections.ConnectedDevices.ShouldBe(0);
    }

    private static async Task<SseReader> OpenAsync(HttpClient client)
    {
        var response = await client.SendAsync(new HttpRequestMessage(HttpMethod.Get, Events), HttpCompletionOption.ResponseHeadersRead, TestContext.Current.CancellationToken);
        response.EnsureSuccessStatusCode();
        response.Content.Headers.ContentType!.MediaType.ShouldBe("text/event-stream");
        return new SseReader(await response.Content.ReadAsStreamAsync(TestContext.Current.CancellationToken));
    }

    private static async Task<SseFrame> NextAsync(SseReader reader) =>
        (await reader.NextAsync(TestContext.Current.CancellationToken).WaitAsync(Patience, TestContext.Current.CancellationToken))!;
}
