using Atril.Core.Live;

namespace Atril.Core.Tests.Live;

public sealed class ScreenTargetTests
{
    private const double FourByThree = 1.3333;
    private const double Widescreen = 1.7778;

    [Fact]
    public void AFourByThreeSlideOnAWideProjectorDropsTheSideBars()
    {
        var window = new ScreenTarget(42, 0, 0, 1920, 1080);

        window.FitSlide(FourByThree).ShouldBe(new ScreenTarget(42, 240, 0, 1440, 1080));
    }

    [Fact]
    public void AWideSlideOnAFourByThreeProjectorDropsTheTopAndBottomBars()
    {
        var window = new ScreenTarget(42, 0, 0, 1024, 768);

        window.FitSlide(Widescreen).ShouldBe(new ScreenTarget(42, 0, 96, 1024, 576));
    }

    [Fact]
    public void TheRectangleFollowsTheWindowOnASecondMonitor()
    {
        var window = new ScreenTarget(7, 1920, -120, 1366, 768);

        window.FitSlide(FourByThree).ShouldBe(new ScreenTarget(7, 1920 + 171, -120, 1024, 768));
    }

    [Fact]
    public void AWindowWithTheSlideAspectStaysTheSame()
    {
        var window = new ScreenTarget(1, 0, 0, 1920, 1080);

        window.FitSlide(Widescreen).ShouldBe(window);
    }

    [Theory]
    [InlineData(1366, 768)]
    [InlineData(1360, 768)]
    [InlineData(1920, 1082)]
    public void ABarOfAPixelOrTwoIsNotABar(int width, int height)
    {
        var window = new ScreenTarget(1, 0, 0, width, height);

        window.FitSlide(Widescreen).ShouldBe(window);
    }

    [Fact]
    public void AnOddRemainderLeavesTheExtraPixelBelow()
    {
        var window = new ScreenTarget(1, 0, 0, 1680, 1050);

        window.FitSlide(Widescreen).ShouldBe(new ScreenTarget(1, 0, 52, 1680, 945));
    }

    [Theory]
    [InlineData(0)]
    [InlineData(-1.5)]
    [InlineData(double.NaN)]
    [InlineData(double.PositiveInfinity)]
    public void AnUnknownAspectKeepsTheWholeWindow(double aspectRatio)
    {
        var window = new ScreenTarget(1, 10, 20, 1920, 1080);

        window.FitSlide(aspectRatio).ShouldBe(window);
    }
}
