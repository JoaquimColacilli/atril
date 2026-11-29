using System.Collections.Concurrent;
using Atril.Core.Devices;

namespace Atril.Server.Streaming;

public sealed class ConnectionTracker : IDisposable
{
    private readonly IDeviceRegistry _devices;
    private readonly ConcurrentDictionary<string, ConcurrentDictionary<Guid, CancellationTokenSource>> _streams = new(StringComparer.Ordinal);

    public ConnectionTracker(IDeviceRegistry devices)
    {
        ArgumentNullException.ThrowIfNull(devices);
        _devices = devices;
        _devices.Removed += Disconnect;
    }

    public event Action? Changed;

    public int ConnectedDevices => _streams.Count(pair => !pair.Value.IsEmpty);

    public void Dispose() => _devices.Removed -= Disconnect;

    internal StreamLease Open(string deviceId, CancellationToken requestAborted)
    {
        var source = CancellationTokenSource.CreateLinkedTokenSource(requestAborted);
        var id = Guid.NewGuid();
        _streams.GetOrAdd(deviceId, _ => new ConcurrentDictionary<Guid, CancellationTokenSource>()).TryAdd(id, source);
        Changed?.Invoke();
        return new StreamLease(() => Close(deviceId, id), source.Token);
    }

    private void Close(string deviceId, Guid id)
    {
        if (_streams.TryGetValue(deviceId, out var streams) && streams.TryRemove(id, out var source))
        {
            source.Dispose();
            if (streams.IsEmpty)
            {
                _streams.TryRemove(new KeyValuePair<string, ConcurrentDictionary<Guid, CancellationTokenSource>>(deviceId, streams));
            }

            Changed?.Invoke();
        }
    }

    private void Disconnect(string deviceId)
    {
        if (!_streams.TryGetValue(deviceId, out var streams))
        {
            return;
        }

        foreach (var source in streams.Values)
        {
            try
            {
                source.Cancel();
            }
            catch (ObjectDisposedException)
            {
            }
        }
    }
}

internal sealed class StreamLease(Action release, CancellationToken token) : IDisposable
{
    private int _released;

    public CancellationToken Token { get; } = token;

    public void Dispose()
    {
        if (Interlocked.Exchange(ref _released, 1) == 0)
        {
            release();
        }
    }
}
