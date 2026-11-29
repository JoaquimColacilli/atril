using System.Net;
using System.Net.Sockets;

namespace Atril.Core.Pairing;

public sealed class PairingAttemptLimiter
{
    private const int MaxFailures = 5;
    private const int MaxTrackedAddresses = 1024;
    private const int IPv6PrefixBytes = 8;
    private static readonly TimeSpan Window = TimeSpan.FromMinutes(5);

    private readonly TimeProvider _time;
    private readonly Lock _gate = new();
    private readonly Dictionary<IPAddress, List<DateTimeOffset>> _attempts = [];

    public PairingAttemptLimiter(TimeProvider time)
    {
        ArgumentNullException.ThrowIfNull(time);
        _time = time;
    }

    public bool TryBegin(IPAddress address, out TimeSpan retryAfter)
    {
        var key = Normalize(address);
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            if (Blocked(key, now, out retryAfter))
            {
                return false;
            }

            Record(key, now);
            return true;
        }
    }

    public void Succeeded(IPAddress address)
    {
        var key = Normalize(address);
        lock (_gate)
        {
            if (_attempts.TryGetValue(key, out var attempts) && attempts.Count > 0)
            {
                attempts.RemoveAt(attempts.Count - 1);
                if (attempts.Count == 0)
                {
                    _attempts.Remove(key);
                }
            }
        }
    }

    public void RegisterFailure(IPAddress address)
    {
        var key = Normalize(address);
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            Record(key, now);
        }
    }

    public bool IsBlocked(IPAddress address, out TimeSpan retryAfter)
    {
        var key = Normalize(address);
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            return Blocked(key, now, out retryAfter);
        }
    }

    private static IPAddress Normalize(IPAddress address)
    {
        ArgumentNullException.ThrowIfNull(address);
        if (address.IsIPv4MappedToIPv6)
        {
            return address.MapToIPv4();
        }

        if (address.AddressFamily != AddressFamily.InterNetworkV6)
        {
            return address;
        }

        var bytes = address.GetAddressBytes();
        Array.Clear(bytes, IPv6PrefixBytes, bytes.Length - IPv6PrefixBytes);
        return new IPAddress(bytes);
    }

    private static void Prune(List<DateTimeOffset> attempts, DateTimeOffset now) =>
        attempts.RemoveAll(attempt => now - attempt >= Window);

    private bool Blocked(IPAddress key, DateTimeOffset now, out TimeSpan retryAfter)
    {
        retryAfter = TimeSpan.Zero;
        if (!_attempts.TryGetValue(key, out var attempts))
        {
            return false;
        }

        Prune(attempts, now);
        if (attempts.Count == 0)
        {
            _attempts.Remove(key);
            return false;
        }

        if (attempts.Count < MaxFailures)
        {
            return false;
        }

        retryAfter = attempts[0] + Window - now;
        return true;
    }

    private void Record(IPAddress key, DateTimeOffset now)
    {
        if (_attempts.Count >= MaxTrackedAddresses)
        {
            PruneAll(now);
        }

        if (!_attempts.TryGetValue(key, out var attempts))
        {
            attempts = [];
            _attempts[key] = attempts;
        }

        Prune(attempts, now);
        attempts.Add(now);
    }

    private void PruneAll(DateTimeOffset now)
    {
        foreach (var (key, attempts) in _attempts.ToArray())
        {
            Prune(attempts, now);
            if (attempts.Count == 0)
            {
                _attempts.Remove(key);
            }
        }
    }
}
