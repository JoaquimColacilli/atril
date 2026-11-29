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
    public void AttemptsCountBeforeTheirResultArrives()
    {
        var limiter = new PairingAttemptLimiter(_time);
        for (var attempt = 0; attempt < 5; attempt++)
        {
            limiter.TryBegin(Phone, out _).ShouldBeTrue();
        }

        limiter.TryBegin(Phone, out var retryAfter).ShouldBeFalse();
        retryAfter.ShouldBe(TimeSpan.FromMinutes(5));
    }

    [Fact]
    public void ASuccessfulAttemptDoesNotCount()
    {
        var limiter = new PairingAttemptLimiter(_time);
        for (var attempt = 0; attempt < 6; attempt++)
        {
            limiter.TryBegin(Phone, out _).ShouldBeTrue();
            limiter.Succeeded(Phone);
        }

        limiter.IsBlocked(Phone, out _).ShouldBeFalse();
    }

    [Fact]
    public void IPv6AddressesInTheSameSlash64ShareTheLimit()
    {
        var limiter = new PairingAttemptLimiter(_time);
        Fail(limiter, IPAddress.Parse("fe80::1"), 5);

        limiter.IsBlocked(IPAddress.Parse("fe80::abcd:1234"), out _).ShouldBeTrue();
        limiter.IsBlocked(IPAddress.Parse("fe80:0:0:1::1"), out _).ShouldBeFalse();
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
