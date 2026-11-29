using System.Globalization;
using System.Net.ServerSentEvents;
using System.Text.Json;
using System.Threading.Channels;
using Atril.Core.Protocol;
using Atril.Core.State;

namespace Atril.Server.Streaming;

internal static class EventStream
{
    private static readonly TimeSpan PingInterval = TimeSpan.FromSeconds(15);
    private static readonly TimeSpan ReconnectionInterval = TimeSpan.FromSeconds(2);

    public static async IAsyncEnumerable<SseItem<string>> Read(StateStore state, TimeProvider time, StreamLease lease)
    {
        using var ownedLease = lease;
        var channel = Channel.CreateBounded<StateSnapshot>(new BoundedChannelOptions(1)
        {
            FullMode = BoundedChannelFullMode.DropOldest,
            SingleReader = true,
        });
        using var subscription = state.Subscribe(snapshot => channel.Writer.TryWrite(snapshot));

        var current = state.Current;
        var lastRevision = current.Revision;
        yield return StateItem(current, ReconnectionInterval);

        while (!ownedLease.Token.IsCancellationRequested)
        {
            var next = await WaitAsync(channel.Reader, time, ownedLease.Token);
            if (ownedLease.Token.IsCancellationRequested)
            {
                yield break;
            }

            if (next is null)
            {
                yield return new SseItem<string>("{}", "ping");
                continue;
            }

            if (next.Revision <= lastRevision)
            {
                continue;
            }

            lastRevision = next.Revision;
            yield return StateItem(next, null);
        }
    }

    private static async Task<StateSnapshot?> WaitAsync(ChannelReader<StateSnapshot> reader, TimeProvider time, CancellationToken cancellationToken)
    {
        using var ping = new CancellationTokenSource(PingInterval, time);
        using var linked = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken, ping.Token);
        try
        {
            return await reader.ReadAsync(linked.Token);
        }
        catch (OperationCanceledException)
        {
            return null;
        }
    }

    private static SseItem<string> StateItem(StateSnapshot snapshot, TimeSpan? reconnection) =>
        new(JsonSerializer.Serialize(snapshot, AtrilJsonContext.Default.StateSnapshot), "state")
        {
            EventId = snapshot.Revision.ToString(CultureInfo.InvariantCulture),
            ReconnectionInterval = reconnection,
        };
}
