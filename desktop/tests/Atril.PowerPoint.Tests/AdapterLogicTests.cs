using Atril.Core.Protocol;
using Atril.Core.Show;
using Atril.PowerPoint.Adapter;

namespace Atril.PowerPoint.Tests;

public sealed class AdapterLogicTests
{
    [Theory]
    [InlineData(unchecked((int)0x80010108), "Detached")]
    [InlineData(unchecked((int)0x80010007), "Detached")]
    [InlineData(unchecked((int)0x80010012), "Detached")]
    [InlineData(unchecked((int)0x800401FD), "Detached")]
    [InlineData(unchecked((int)0x800706BA), "Detached")]
    [InlineData(unchecked((int)0x800706BE), "Detached")]
    [InlineData(unchecked((int)0x80010001), "Busy")]
    [InlineData(unchecked((int)0x8001010A), "Busy")]
    [InlineData(unchecked((int)0x80020006), "MissingMember")]
    [InlineData(unchecked((int)0x80020003), "MissingMember")]
    [InlineData(unchecked((int)0x80004005), "Transient")]
    public void ClassifiesComErrors(int hresult, string expected)
    {
        ComErrors.Classify(hresult).ToString().ShouldBe(expected);
    }

    [Theory]
    [InlineData(0, 3, 0)]
    [InlineData(1, 3, 1)]
    [InlineData(3, 3, 3)]
    [InlineData(5, 3, 3)]
    [InlineData(-1, 3, 0)]
    [InlineData(-2, 3, 3)]
    [InlineData(0, 0, 0)]
    public void ClickIndexIsKeptWithinTheTotal(int index, int count, int done)
    {
        ClickIndex.Normalize(index, count).ShouldBe(new ClickProgress(done, count));
    }

    [Fact]
    public void NegativeClickCountMeansNoAnimations()
    {
        ClickIndex.Normalize(0, -1).ShouldBe(new ClickProgress(0, 0));
    }

    [Theory]
    [InlineData("Leer Juan 3:16.\rPausa.", "Leer Juan 3:16.\nPausa.")]
    [InlineData("Uno\r\nDos", "Uno\nDos")]
    [InlineData("Uno\vDos", "Uno\nDos")]
    [InlineData("¿Qué? 🙌  \r\r", "¿Qué? 🙌")]
    [InlineData("", "")]
    public void NotesUseNewLinesAndNoTrailingSpace(string raw, string expected)
    {
        NotesText.Normalize(raw).ShouldBe(expected);
    }

    [Theory]
    [InlineData(1, ShowStatus.Running)]
    [InlineData(2, ShowStatus.Paused)]
    [InlineData(3, ShowStatus.Black)]
    [InlineData(4, ShowStatus.White)]
    [InlineData(5, ShowStatus.Ended)]
    public void MapsTheViewState(int state, ShowStatus expected)
    {
        PowerPointMaps.Status(state).ShouldBe(expected);
    }

    [Theory]
    [InlineData(1, ShowRange.All)]
    [InlineData(2, ShowRange.Range)]
    [InlineData(3, ShowRange.Custom)]
    public void MapsTheShowRange(int rangeType, ShowRange expected)
    {
        PowerPointMaps.Range(rangeType).ShouldBe(expected);
    }

    [Theory]
    [InlineData(0, 150)]
    [InlineData(9_999, 150)]
    [InlineData(10_000, -1)]
    public void MessageFilterRetriesForTenSeconds(int elapsedMilliseconds, int expected)
    {
        BusyRetryPolicy.Delay(elapsedMilliseconds).ShouldBe(expected);
    }

    [Fact]
    public void BuildsTheFixtureScenario()
    {
        var presentation = Presentation(24, hidden: [7]);

        var show = SnapshotBuilder.Show(
            presentation,
            new ShowReading(ShowStatus.Running, 6, new ClickProgress(1, 3), new DateTimeOffset(2026, 11, 29, 18, 10, 0, TimeSpan.Zero)),
            index => index == 6 ? $"/v1/presentations/{presentation.Id}/slides/6.png" : null);

        show.Position.ShouldBe(6);
        show.Total.ShouldBe(23);
        show.Current.ShouldBe(new CurrentSlide(6, $"/v1/presentations/{presentation.Id}/slides/6.png", "Notas 6", false, new ClickProgress(1, 3)));
        show.Next.ShouldBe(new NextSlide(8, null, "Notas 8"));
    }

    [Fact]
    public void HiddenCurrentSlideHasNoPosition()
    {
        var presentation = Presentation(24, hidden: [7]);

        var show = SnapshotBuilder.Show(presentation, new ShowReading(ShowStatus.Running, 7, null, DateTimeOffset.UnixEpoch), _ => null);

        show.Position.ShouldBeNull();
        show.Current.Hidden.ShouldBeTrue();
        show.Current.Clicks.ShouldBeNull();
        show.Next!.Index.ShouldBe(8);
    }

    [Fact]
    public void WithoutAShowOnlyTheOrderMatters()
    {
        var context = Context(missing: [3, 1, 5], hidden: [5]);

        ExportPlanner.Next(context).ShouldBe(1);
    }

    [Fact]
    public void HiddenSlidesAreExportedLast()
    {

        ExportPlanner.Next(Context(missing: [5, 6], hidden: [5])).ShouldBe(6);
    }

    [Fact]
    public void DuringTheShowOnlyCurrentAndNextAreExported()
    {
        var context = Context(missing: [2, 9, 10], showCurrent: 9, showNext: 10, lastExport: TimeSpan.FromMilliseconds(120));

        ExportPlanner.Next(context).ShouldBe(9);
        ExportPlanner.Next(context with { Missing = [2, 10] }).ShouldBe(10);
        ExportPlanner.Next(context with { Missing = [2] }).ShouldBeNull();
    }

    [Fact]
    public void DuringTheShowNothingIsExportedRightAfterAChange()
    {
        var context = Context(missing: [9], showCurrent: 9, showNext: 10, lastExport: TimeSpan.FromMilliseconds(120), sinceChange: TimeSpan.FromMilliseconds(500));

        ExportPlanner.Next(context).ShouldBeNull();
        ExportPlanner.Next(context with { SinceChange = TimeSpan.FromMilliseconds(701) }).ShouldBe(9);
    }

    [Fact]
    public void DuringTheShowSlowOrUnmeasuredExportsAreSkipped()
    {
        var context = Context(missing: [9], showCurrent: 9, showNext: 10, lastExport: TimeSpan.FromMilliseconds(250));

        ExportPlanner.Next(context).ShouldBeNull();
        ExportPlanner.Next(context with { LastExportDuration = null }).ShouldBeNull();
    }

    [Fact]
    public void RequestedSlidesGoFirstWithoutAShow()
    {
        ExportPlanner.Next(Context(missing: [1, 2, 7]) with { Requested = [7] }).ShouldBe(7);
    }

    [Fact]
    public void SlidesThatFailedThreeTimesAreSkipped()
    {
        var context = Context(missing: [1, 2]) with { Failures = new Dictionary<int, int> { [1] = 3 } };

        ExportPlanner.Next(context).ShouldBe(2);
    }

    private static PresentationModel Presentation(int count, int[] hidden) =>
        new(
            "p_8f2a6c1d9e4b7a30",
            "Domingo 30 de noviembre",
            Enumerable.Range(1, count).Select(index => new SlideModel(new SlideMeta(index, 255 + index, hidden.Contains(index)), $"Notas {index}")).ToArray(),
            1.7778,
            new ShowSettings(ShowRange.All, 0, 0, null, false));

    private static ExportContext Context(
        int[] missing,
        int[]? hidden = null,
        int? showCurrent = null,
        int? showNext = null,
        TimeSpan? lastExport = null,
        TimeSpan? sinceChange = null) =>
        new(
            missing,
            Enumerable.Range(1, 12).ToArray(),
            hidden ?? [],
            showCurrent is not null,
            showCurrent,
            showNext,
            sinceChange ?? TimeSpan.FromSeconds(10),
            lastExport,
            new Dictionary<int, int>());
}
