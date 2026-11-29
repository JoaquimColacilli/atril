using Atril.Core.Pairing;
using Microsoft.Extensions.Time.Testing;

namespace Atril.Core.Tests.Pairing;

public sealed class PairingCodeIssuerTests
{
    private readonly FakeTimeProvider _time = new(new DateTimeOffset(2026, 11, 29, 18, 0, 0, TimeSpan.Zero));

    [Fact]
    public void CodeHasSixDigitsWithLeadingZeros()
    {
        var issuer = new PairingCodeIssuer(_time, () => 42);

        issuer.Issue().Value.ShouldBe("000042");
    }

    [Fact]
    public void CodeExpiresAfterTenMinutes()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        var code = issuer.Issue();

        code.ExpiresAt.ShouldBe(_time.GetUtcNow() + TimeSpan.FromMinutes(10));
        _time.Advance(TimeSpan.FromMinutes(10));

        issuer.TryConsume("482913").ShouldBeFalse();
    }

    [Fact]
    public void CodeWorksUntilItExpires()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        issuer.Issue();
        _time.Advance(TimeSpan.FromMinutes(10) - TimeSpan.FromSeconds(1));

        issuer.TryConsume("482913").ShouldBeTrue();
    }

    [Fact]
    public void CodeIsSingleUse()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        issuer.Issue();

        issuer.TryConsume("482913").ShouldBeTrue();
        issuer.TryConsume("482913").ShouldBeFalse();
    }

    [Fact]
    public void RenewingInvalidatesThePreviousCode()
    {
        var numbers = new Queue<int>([111111, 222222]);
        var issuer = new PairingCodeIssuer(_time, numbers.Dequeue);
        issuer.Issue();
        issuer.Issue();

        issuer.TryConsume("111111").ShouldBeFalse();
        issuer.TryConsume("222222").ShouldBeTrue();
    }

    [Fact]
    public void WrongOrMissingCodeIsRejected()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);

        issuer.TryConsume("482913").ShouldBeFalse();
        issuer.Issue();
        issuer.TryConsume("482914").ShouldBeFalse();
        issuer.TryConsume("").ShouldBeFalse();
    }

    [Fact]
    public void TenWrongCodesInvalidateTheCode()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        issuer.Issue();
        for (var attempt = 0; attempt < 10; attempt++)
        {
            issuer.TryConsume("000000").ShouldBeFalse();
        }

        issuer.Current.ShouldBeNull();
        issuer.TryConsume("482913").ShouldBeFalse();
    }

    [Fact]
    public void NineWrongCodesStillAllowTheRightOne()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        issuer.Issue();
        for (var attempt = 0; attempt < 9; attempt++)
        {
            issuer.TryConsume("000000").ShouldBeFalse();
        }

        issuer.TryConsume("482913").ShouldBeTrue();
    }

    [Fact]
    public void RenewingResetsTheWrongCodeCount()
    {
        var issuer = new PairingCodeIssuer(_time, () => 482913);
        issuer.Issue();
        for (var attempt = 0; attempt < 9; attempt++)
        {
            issuer.TryConsume("000000").ShouldBeFalse();
        }

        issuer.Issue();
        issuer.TryConsume("000000").ShouldBeFalse();

        issuer.TryConsume("482913").ShouldBeTrue();
    }

    [Fact]
    public void FixedCodeNeverExpiresAndCanBeReused()
    {
        var issuer = PairingCodeIssuer.Fixed("123456", _time);
        _time.Advance(TimeSpan.FromHours(5));

        issuer.TryConsume("123456").ShouldBeTrue();
        issuer.TryConsume("123456").ShouldBeTrue();
        issuer.Current!.Value.ShouldBe("123456");
    }
}
