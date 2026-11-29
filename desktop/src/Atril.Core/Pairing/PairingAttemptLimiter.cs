using System.Net;

namespace Atril.Core.Pairing;

public sealed class PairingAttemptLimiter
{
    private const int MaxFailures = 5;
    private const int MaxTrackedAddresses = 1024;
    private static readonly TimeSpan Window = TimeSpan.FromMinutes(5);

    private readonly TimeProvider _time;
    private readonly Lock _gate = new();
    private readonly Dictionary<IPAddress, Queue<DateTimeOffset>> _failures = [];

    public PairingAttemptLimiter(TimeProvider time)
    {
        ArgumentNullException.ThrowIfNull(time);
        _time = time;
    }

    public void RegisterFailure(IPAddress address)
    {
        var key = Normalize(address);
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            if (_failures.Count >= MaxTrackedAddresses)
            {
                PruneAll(now);
            }

            if (!_failures.TryGetValue(key, out var failures))
            {
                failures = new Queue<DateTimeOffset>();
                _failures[key] = failures;
            }

            Prune(failures, now);
            failures.Enqueue(now);
        }
    }

    public bool IsBlocked(IPAddress address, out TimeSpan retryAfter)
    {
        var key = Normalize(address);
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            retryAfter = TimeSpan.Zero;
            if (!_failures.TryGetValue(key, out var failures))
            {
                return false;
            }

            Prune(failures, now);
            if (failures.Count == 0)
            {
                _failures.Remove(key);
                return false;
            }

            if (failures.Count < MaxFailures)
            {
                return false;
            }

            retryAfter = failures.Peek() + Window - now;
            return true;
        }
    }

    private static IPAddress Normalize(IPAddress address)
    {
        ArgumentNullException.ThrowIfNull(address);
        return address.IsIPv4MappedToIPv6 ? address.MapToIPv4() : address;
    }

    private static void Prune(Queue<DateTimeOffset> failures, DateTimeOffset now)
    {
        while (failures.Count > 0 && now - failures.Peek() >= Window)
        {
            failures.Dequeue();
        }
    }

    private void PruneAll(DateTimeOffset now)
    {
        foreach (var (key, failures) in _failures.ToArray())
        {
            Prune(failures, now);
            if (failures.Count == 0)
            {
                _failures.Remove(key);
            }
        }
    }
}
