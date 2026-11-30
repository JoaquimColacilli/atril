using Atril.Core.Devices;

namespace Atril.Server.Streaming;

public sealed class ConnectionTracker : IDisposable
{
    private readonly IDeviceRegistry _devices;
    private readonly Lock _gate = new();
    private readonly Dictionary<string, Dictionary<Guid, CancellationTokenSource>> _streams = new(StringComparer.Ordinal);

    public ConnectionTracker(IDeviceRegistry devices)
    {
        ArgumentNullException.ThrowIfNull(devices);
        _devices = devices;
        _devices.Removed += Disconnect;
    }

    public int ConnectedDevices
    {
        get
        {
            lock (_gate)
            {
                return _streams.Count;
            }
        }
    }

    public void Dispose() => _devices.Removed -= Disconnect;

    internal StreamLease Open(string deviceId, CancellationToken requestAborted)
    {
        var source = CancellationTokenSource.CreateLinkedTokenSource(requestAborted);
        var id = Guid.NewGuid();
        lock (_gate)
        {
            if (!_streams.TryGetValue(deviceId, out var streams))
            {
                streams = [];
                _streams[deviceId] = streams;
            }

            streams[id] = source;
        }

        return new StreamLease(() => Close(deviceId, id), source.Token);
    }

    private void Close(string deviceId, Guid id)
    {
        CancellationTokenSource? source = null;
        lock (_gate)
        {
            if (_streams.TryGetValue(deviceId, out var streams) && streams.Remove(id, out source) && streams.Count == 0)
            {
                _streams.Remove(deviceId);
            }
        }

        source?.Dispose();
    }

    public void DisconnectAll()
    {
        string[] devices;
        lock (_gate)
        {
            devices = [.. _streams.Keys];
        }

        foreach (var device in devices)
        {
            Disconnect(device);
        }
    }

    private void Disconnect(string deviceId)
    {
        CancellationTokenSource[] sources;
        lock (_gate)
        {
            sources = _streams.TryGetValue(deviceId, out var streams) ? [.. streams.Values] : [];
        }

        foreach (var source in sources)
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
