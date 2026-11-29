using System.Text.RegularExpressions;
using Atril.Core.Identity;

namespace Atril.Core.Tests.Identity;

public sealed partial class IdentifierTests
{
    private static readonly PresentationFingerprint Base = new(
        @"C:\Users\pastor\Documents\Domingo.pptx",
        [256, 257, 258],
        new DateTimeOffset(2026, 11, 28, 22, 0, 0, TimeSpan.Zero),
        1_234_567,
        0);

    [Fact]
    public void HostIdHasPrefixAndSixteenHex()
    {
        HostIdFormat().IsMatch(HostId.Create()).ShouldBeTrue();
        HostId.Create().ShouldNotBe(HostId.Create());
    }

    [Fact]
    public void PresentationIdHasPrefixAndSixteenHex()
    {
        PresentationIdFormat().IsMatch(PresentationId.Compute(Base)).ShouldBeTrue();
    }

    [Fact]
    public void PresentationIdIsStableForTheSameInputs()
    {
        PresentationId.Compute(Base).ShouldBe(PresentationId.Compute(Base with { SlideIds = [256, 257, 258] }));
    }

    [Fact]
    public void PresentationIdChangesWhenAnyInputChanges()
    {
        var original = PresentationId.Compute(Base);

        PresentationId.Compute(Base with { PathOrName = "Domingo.pptx" }).ShouldNotBe(original);
        PresentationId.Compute(Base with { SlideIds = [256, 258, 257] }).ShouldNotBe(original);
        PresentationId.Compute(Base with { LastWriteUtc = Base.LastWriteUtc!.Value.AddSeconds(1) }).ShouldNotBe(original);
        PresentationId.Compute(Base with { Size = 1_234_568 }).ShouldNotBe(original);
        PresentationId.Compute(Base with { Regeneration = 1 }).ShouldNotBe(original);
        PresentationId.Compute(Base with { LastWriteUtc = null, Size = null }).ShouldNotBe(original);
    }

    [GeneratedRegex("^h_[a-f0-9]{16}$")]
    private static partial Regex HostIdFormat();

    [GeneratedRegex("^p_[a-f0-9]{16}$")]
    private static partial Regex PresentationIdFormat();
}
