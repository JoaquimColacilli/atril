using Atril.Core.Show;

namespace Atril.Core.Tests.Show;

public sealed class ShowSequenceTests
{
    [Fact]
    public void FullShowCountsEverySlide()
    {
        var sequence = ShowSequence.Create(Slides(8), All());

        sequence.Total.ShouldBe(8);
        sequence.Locate(1).ShouldBe(new ShowPoint(1, 2));
        sequence.Locate(8).ShouldBe(new ShowPoint(8, null));
    }

    [Fact]
    public void RangeLimitsTheShow()
    {
        var sequence = ShowSequence.Create(Slides(12), new ShowSettings(ShowRange.Range, 3, 10, null, false));

        sequence.Total.ShouldBe(8);
        sequence.Locate(3).ShouldBe(new ShowPoint(1, 4));
        sequence.Locate(10).ShouldBe(new ShowPoint(8, null));
    }

    [Fact]
    public void SlideOutsideTheRangeHasNoPosition()
    {
        var sequence = ShowSequence.Create(Slides(12), new ShowSettings(ShowRange.Range, 3, 10, null, false));

        sequence.Locate(1).ShouldBe(new ShowPoint(null, 3));
        sequence.Locate(11).ShouldBe(new ShowPoint(null, null));
    }

    [Fact]
    public void CustomShowFollowsItsOwnOrder()
    {
        var sequence = ShowSequence.Create(Slides(8), new ShowSettings(ShowRange.Custom, 0, 0, [260, 257, 262], false));

        sequence.Total.ShouldBe(3);
        sequence.Locate(5).ShouldBe(new ShowPoint(1, 2));
        sequence.Locate(2).ShouldBe(new ShowPoint(2, 7));
        sequence.Locate(7).ShouldBe(new ShowPoint(3, null));
    }

    [Fact]
    public void HiddenSlidesAtTheStartMiddleAndEndAreSkipped()
    {
        var sequence = ShowSequence.Create(Slides(8, 1, 4, 8), All());

        sequence.Total.ShouldBe(5);
        sequence.Locate(2).ShouldBe(new ShowPoint(1, 3));
        sequence.Locate(3).ShouldBe(new ShowPoint(2, 5));
        sequence.Locate(7).ShouldBe(new ShowPoint(5, null));
    }

    [Fact]
    public void HiddenCurrentHasNoPositionAndPointsToTheNextVisible()
    {
        var sequence = ShowSequence.Create(Slides(8, 4), All());

        sequence.Locate(4).ShouldBe(new ShowPoint(null, 5));
    }

    [Fact]
    public void LoopWrapsToTheFirstVisibleSlide()
    {
        var sequence = ShowSequence.Create(Slides(8, 1), All(loop: true));

        sequence.Locate(8).ShouldBe(new ShowPoint(7, 2));
    }

    [Fact]
    public void SingleSlideHasNothingNextEvenWithLoop()
    {
        ShowSequence.Create(Slides(1), All()).Locate(1).ShouldBe(new ShowPoint(1, null));
        ShowSequence.Create(Slides(1), All(loop: true)).Locate(1).ShouldBe(new ShowPoint(1, null));
    }

    [Fact]
    public void AllHiddenButOne()
    {
        var sequence = ShowSequence.Create(Slides(5, 1, 2, 4, 5), All());

        sequence.Total.ShouldBe(1);
        sequence.Locate(3).ShouldBe(new ShowPoint(1, null));
        sequence.Locate(1).ShouldBe(new ShowPoint(null, 3));
    }

    [Fact]
    public void MatchesTheFixtureScenario()
    {
        var sequence = ShowSequence.Create(Slides(24, 7), All());
        var looping = ShowSequence.Create(Slides(24, 7), All(loop: true));

        sequence.Total.ShouldBe(23);
        sequence.Locate(6).ShouldBe(new ShowPoint(6, 8));
        sequence.Locate(7).ShouldBe(new ShowPoint(null, 8));
        sequence.Locate(24).ShouldBe(new ShowPoint(23, null));
        looping.Locate(24).ShouldBe(new ShowPoint(23, 1));
    }

    private static SlideMeta[] Slides(int count, params int[] hidden) =>
        Enumerable.Range(1, count).Select(index => new SlideMeta(index, 255 + index, hidden.Contains(index))).ToArray();

    private static ShowSettings All(bool loop = false) => new(ShowRange.All, 0, 0, null, loop);
}
