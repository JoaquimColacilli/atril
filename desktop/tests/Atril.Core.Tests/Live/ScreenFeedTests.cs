using System.Diagnostics;
using Atril.Core.Live;
using Atril.Core.Protocol;
using Atril.Core.State;

namespace Atril.Core.Tests.Live;

public sealed class ScreenFeedTests : IDisposable
{
    private static readonly HostInfo Host = new("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", "0.1.1");
    private static readonly ScreenTarget Target = new(1, 1366, 0, 1280, 720);
    private static readonly CaptureTimings Fast = new(
        TimeSpan.FromMilliseconds(20),
        TimeSpan.FromMilliseconds(400),
        TimeSpan.FromMilliseconds(20),
        TimeSpan.FromSeconds(1));

    private readonly StateStore _state = new(Host, TimeProvider.System);
    private readonly LiveCaptures _captures = new();
    private readonly FakeGrabber _grabber = new();

    [Fact]
    public void AChangeGoesOutWithItsFirstCapture()
    {
        using var feed = Start();

        feed.Change(Content(6, ShowStatus.Running), Target);

        var show = Eventually(() => _state.Current.Show is { Current.Screen: not null } current ? current : null);
        show.Current.Index.ShouldBe(6);
        _captures.TryGet(show.Current.Screen![9..^4], out var capture).ShouldBeTrue();
        capture.ContentType.ShouldBe(LiveCaptures.Jpeg);
    }

    [Fact]
    public void TheChangeWaitsForItsCapture()
    {
        _grabber.Delay = TimeSpan.FromMilliseconds(150);
        using var feed = Start();
        feed.Change(Content(5, ShowStatus.Running), null);

        feed.Change(Content(6, ShowStatus.Running), Target);

        _state.Current.Show!.Current.Index.ShouldBe(5);
        Eventually(() => _state.Current.Show is { Current.Index: 6 } current ? current : null).Current.Screen.ShouldNotBeNull();
    }

    [Fact]
    public void WithoutATargetTheChangeGoesOutAtOnceWithoutScreen()
    {
        using var feed = Start();

        feed.Change(Content(6, ShowStatus.Black), null);

        _state.Current.Show!.Status.ShouldBe(ShowStatus.Black);
        _state.Current.Show.Current.Screen.ShouldBeNull();
    }

    [Fact]
    public void AFailedCaptureStillPublishesTheChange()
    {
        _grabber.Fails = true;
        using var feed = Start();

        feed.Change(Content(6, ShowStatus.Running), Target);

        Eventually(() => _state.Current.Show is { Current.Index: 6 } current ? current : null).Current.Screen.ShouldBeNull();
    }

    [Fact]
    public void ABlankCaptureIsNeverPublished()
    {
        _grabber.Blank = true;
        using var feed = Start();

        feed.Change(Content(6, ShowStatus.Running), Target);

        Eventually(() => _state.Current.Show is { Current.Index: 6 } current ? current : null).Current.Screen.ShouldBeNull();
    }

    [Fact]
    public void ARefreshKeepsTheCurrentScreen()
    {
        using var feed = Start();
        feed.Change(Content(6, ShowStatus.Running), Target);
        var screen = Eventually(() => _state.Current.Show?.Current.Screen);

        feed.Refresh(Content(6, ShowStatus.Running, "Notas nuevas"));

        Eventually(() => _state.Current.Show is { Current.Notes: "Notas nuevas" } current ? current : null).Current.Screen.ShouldBe(screen);
    }

    public void Dispose() => _state.Dispose();

    private ScreenFeed Start()
    {
        var feed = new ScreenFeed(_state, _captures, _grabber, TimeProvider.System, Fast);
        feed.Start();
        return feed;
    }

    private static HostContent Content(int index, ShowStatus status, string notes = "Notas") =>
        new(
            PowerPointStatus.Connected,
            new PresentationInfo("p_8f2a6c1d9e4b7a30", "Domingo", 24, 1.7778, 24),
            new ShowState(status, DateTimeOffset.UnixEpoch, index, 23, false, new CurrentSlide(index, null, notes, false, new ClickProgress(0, 3)), null));

    private static T Eventually<T>(Func<T?> probe)
        where T : class
    {
        var started = Stopwatch.GetTimestamp();
        while (Stopwatch.GetElapsedTime(started) < TimeSpan.FromSeconds(5))
        {
            if (probe() is { } value)
            {
                return value;
            }

            Thread.Sleep(10);
        }

        throw new TimeoutException("La condición no se cumplió en 5 s.");
    }

    private sealed class FakeGrabber : IScreenGrabber
    {
        public bool Fails { get; set; }

        public bool Blank { get; set; }

        public TimeSpan Delay { get; set; }

        public string ContentType => LiveCaptures.Jpeg;

        public IScreenFrame? Grab(ScreenTarget target)
        {
            if (Delay > TimeSpan.Zero)
            {
                Thread.Sleep(Delay);
            }

            return Fails ? null : new Frame(Blank);
        }

        private sealed class Frame(bool blank) : IScreenFrame
        {
            public ulong Fingerprint => 7;

            public bool Blank => blank;

            public byte[]? Encode() => [0xFF, 0xD8, 0xFF, 0xD9];

            public void Dispose()
            {
            }
        }
    }
}
