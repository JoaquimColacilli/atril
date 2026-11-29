using System.Net;
using Atril.Core.Pairing;
using Microsoft.Extensions.Time.Testing;

namespace Atril.Core.Tests.Pairing;

public sealed class PairingAttemptLimiterTests
{
    private static readonly IPAddress Phone = IPAddress.Parse("192.168.0.40");
    private static readonly IPAddress Tablet = IPAddress.Parse("192.168.0.41");

    private readonly FakeTimeProvider _time = new(new DateTimeOffset(2026, 11, 29, 18, 0, 0, TimeSpan.Zero));

    [Fact]
    public void FourFailuresDoNotBlock()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, Phone, 4);

        limiter.IsBlocked(Phone, out _).ShouldBeFalse();
    }

    [Fact]
    public void FiveFailuresInFiveMinutesBlockTheAddress()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, Phone, 5);

        limiter.IsBlocked(Phone, out var retryAfter).ShouldBeTrue();
        retryAfter.ShouldBe(TimeSpan.FromMinutes(5));
    }

    [Fact]
    public void BlockReleasesWhenTheWindowPasses()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, Phone, 5);

        _time.Advance(TimeSpan.FromMinutes(5));

        limiter.IsBlocked(Phone, out _).ShouldBeFalse();
    }

    [Fact]
    public void RetryAfterCountsFromTheOldestFailureInTheWindow()
    {
        var limiter = new PairingAttemptLimiter(_time);
        limiter.RegisterFailure(Phone);
        _time.Advance(TimeSpan.FromMinutes(2));
        Fail(limiter, Phone, 4);

        limiter.IsBlocked(Phone, out var retryAfter).ShouldBeTrue();
        retryAfter.ShouldBe(TimeSpan.FromMinutes(3));
    }

    [Fact]
    public void AddressesAreIndependent()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, Phone, 5);

        limiter.IsBlocked(Tablet, out _).ShouldBeFalse();
    }

    [Fact]
    public void MappedIpv4CountsAsTheSameAddress()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, Phone.MapToIPv6(), 3);
        Fail(limiter, Phone, 2);

        limiter.IsBlocked(Phone, out _).ShouldBeTrue();
    }

    private static void Fail(PairingAttemptLimiter limiter, IPAddress address, int times)
    {
        for (var i = 0; i < times; i++)
        {
            limiter.RegisterFailure(address);
        }
    }
}
