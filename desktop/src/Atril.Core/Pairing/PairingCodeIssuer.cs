using System.Globalization;
using System.Security.Cryptography;
using System.Text;

namespace Atril.Core.Pairing;

public sealed record PairingCode(string Value, DateTimeOffset ExpiresAt);

public sealed class PairingCodeIssuer
{
    private const int MaxWrongCodes = 10;
    private static readonly TimeSpan Lifetime = TimeSpan.FromMinutes(10);

    private readonly TimeProvider _time;
    private readonly Func<int> _nextNumber;
    private readonly bool _fixed;
    private readonly Lock _gate = new();
    private PairingCode? _current;
    private int _wrongCodes;

    public PairingCodeIssuer(TimeProvider time, Func<int>? nextNumber = null)
        : this(time, nextNumber ?? (() => RandomNumberGenerator.GetInt32(0, 1_000_000)), isFixed: false)
    {
    }

    private PairingCodeIssuer(TimeProvider time, Func<int> nextNumber, bool isFixed)
    {
        ArgumentNullException.ThrowIfNull(time);
        _time = time;
        _nextNumber = nextNumber;
        _fixed = isFixed;
    }

    public PairingCode? Current
    {
        get
        {
            lock (_gate)
            {
                return _current is not null && !_fixed && _time.GetUtcNow() >= _current.ExpiresAt ? null : _current;
            }
        }
    }

    public static PairingCodeIssuer Fixed(string code, TimeProvider time)
    {
        ArgumentNullException.ThrowIfNull(code);
        if (code.Length != 6 || !code.All(char.IsAsciiDigit))
        {
            throw new ArgumentException("Pairing code must have six digits.", nameof(code));
        }

        return new PairingCodeIssuer(time, () => 0, isFixed: true)
        {
            _current = new PairingCode(code, DateTimeOffset.MaxValue),
        };
    }

    public PairingCode Issue()
    {
        lock (_gate)
        {
            if (_fixed)
            {
                return _current!;
            }

            var value = (_nextNumber() % 1_000_000).ToString("D6", CultureInfo.InvariantCulture);
            _current = new PairingCode(value, _time.GetUtcNow() + Lifetime);
            _wrongCodes = 0;
            return _current;
        }
    }

    public bool TryConsume(string code)
    {
        ArgumentNullException.ThrowIfNull(code);
        lock (_gate)
        {
            var current = _current;
            if (current is null)
            {
                return false;
            }

            if (!_fixed && _time.GetUtcNow() >= current.ExpiresAt)
            {
                _current = null;
                return false;
            }

            if (!CryptographicOperations.FixedTimeEquals(Encoding.ASCII.GetBytes(code), Encoding.ASCII.GetBytes(current.Value)))
            {
                if (!_fixed && ++_wrongCodes >= MaxWrongCodes)
                {
                    _current = null;
                }

                return false;
            }

            if (!_fixed)
            {
                _current = null;
            }

            return true;
        }
    }
}
