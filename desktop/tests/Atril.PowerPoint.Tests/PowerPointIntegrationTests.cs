using System.Diagnostics;
using System.Runtime.ExceptionServices;
using Atril.Core.Live;
using Atril.Core.Protocol;
using Atril.Core.State;
using Atril.PowerPoint.Adapter;
using Atril.PowerPoint.Com;
using Atril.PowerPoint.SelfTest;
using Microsoft.Extensions.Logging.Abstractions;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.Tests;

[Trait("Category", "PowerPoint")]
public sealed class PowerPointIntegrationTests
{
    private const int Slides = 8;
    private const int Animated = 3;
    private const int Hidden = 5;
    private const string Notes = "Leer despacio: «¿qué significa?»\nPausa 🙌";

    [Fact]
    public void OpenPowerPointWithoutPresentationsIsConnected() => Run(build: false, context =>
    {
        context.Session.Tick();
        context.Session.Published.PowerPoint.ShouldBe(PowerPointStatus.Connected);
        context.Session.Published.Presentation.ShouldBeNull();
    });

    [Fact]
    public void OpeningThePresentationReadsItsMetadata() => Run(build: true, context =>
    {
        context.Session.Tick();
        var presentation = context.Session.Published.Presentation!;
        presentation.SlideCount.ShouldBe(Slides);
        presentation.AspectRatio.ShouldBe(1.7778, 0.001);
        using var scope = new ComScope();
        PresentationReader.Notes(scope, scope.Track(scope.Track(context.Presentation!.Slides)[1])).ShouldBe(Notes);
    });

    [Fact]
    public void StartingTheShowIsRunningAtTheFirstPosition() => Run(build: true, context =>
    {
        context.Start();
        context.WaitFor(show => show is { Status: ShowStatus.Running, Position: 1, Total: Slides - 1 }).ShouldBeTrue();
    });

    [Fact]
    public void NextProducesANewSnapshotQuickly() => Run(build: true, context =>
    {
        context.Start();
        context.WaitFor(show => show?.Current.Index == 1).ShouldBeTrue();
        var clock = Stopwatch.StartNew();
        context.View!.Next();
        context.WaitFor(show => show?.Current.Index == 2).ShouldBeTrue();
        clock.Elapsed.ShouldBeLessThan(TimeSpan.FromMilliseconds(350));
    });

    [Fact]
    public void ClicksAreReportedOnTheAnimatedSlide() => Run(build: true, context =>
    {
        context.Start();
        ((dynamic)context.View!).GotoSlide(Animated);
        context.WaitFor(show => show?.Current.Clicks == new ClickProgress(0, 3)).ShouldBeTrue();
        context.View.Next();
        context.WaitFor(show => show?.Current.Clicks == new ClickProgress(1, 3)).ShouldBeTrue();
    });

    [Fact]
    public void HiddenSlideHasNoPosition() => Run(build: true, context =>
    {
        context.Start();
        ((dynamic)context.View!).GotoSlide(Hidden);
        context.WaitFor(show => show is { Current.Hidden: true, Position: null }).ShouldBeTrue();
    });

    [Fact]
    public void BlackAndWhiteScreensAreReported() => Run(build: true, context =>
    {
        context.Start();
        context.View!.State = PowerPointInterop.PpSlideShowState.ppSlideShowBlackScreen;
        context.WaitFor(show => show?.Status == ShowStatus.Black).ShouldBeTrue();
        context.View.State = PowerPointInterop.PpSlideShowState.ppSlideShowWhiteScreen;
        context.WaitFor(show => show?.Status == ShowStatus.White).ShouldBeTrue();
    });

    [Fact]
    public void LastSlideHasNothingNext() => Run(build: true, context =>
    {
        context.Start();
        ((dynamic)context.View!).GotoSlide(Slides);
        context.WaitFor(show => show is { Current.Index: Slides, Next: null }).ShouldBeTrue();
    });

    [Fact]
    public void EndingAndExitingTheShow() => Run(build: true, context =>
    {
        context.Start();
        ((dynamic)context.View!).GotoSlide(Slides);
        context.View.Next();
        context.WaitFor(show => show is null or { Status: ShowStatus.Ended }).ShouldBeTrue();
        if (context.Session.Published.Show is not null)
        {
            context.View.Exit();
        }

        context.WaitFor(show => show is null).ShouldBeTrue();
    });

    [Fact]
    public void ImagesAreExportedAt1600PixelsWithoutTemporaryFiles() => Run(build: true, context =>
    {
        context.WaitForImages().ShouldBeTrue();
        var id = context.Session.Published.Presentation!.Id;
        var path = context.Cache.PathFor(id, 1);
        using (var stream = File.OpenRead(path))
        {
            var header = new byte[24];
            stream.ReadExactly(header);
            ((header[16] << 24) | (header[17] << 16) | (header[18] << 8) | header[19]).ShouldBe(1600);
            ((header[20] << 24) | (header[21] << 16) | (header[22] << 8) | header[23]).ShouldBe(900);
        }

        Directory.EnumerateFiles(Path.GetDirectoryName(path)!, "*.tmp.png").ShouldBeEmpty();
    });

    [Fact]
    public void SavingAChangedPresentationChangesItsId() => Run(build: true, context =>
    {
        context.Session.Tick();
        var before = context.Session.Published.Presentation!.Id;
        var file = Path.Combine(context.WorkDirectory, "guardada.pptx");
        ((dynamic)context.Presentation!).SaveAs(file);
        context.Session.Tick();
        var saved = context.Session.Published.Presentation!.Id;
        using (var scope = new ComScope())
        {
            var slides = scope.Track(context.Presentation!.Slides);
            scope.Track(slides.Add(Slides + 1, PowerPointInterop.PpSlideLayout.ppLayoutText));
        }

        context.Presentation!.Save();
        context.Session.Tick();
        saved.ShouldNotBe(before);
        context.Session.Published.Presentation!.Id.ShouldNotBe(saved);
    });

    [Fact]
    public void ClosingPowerPointEndsTheProcessAndReportsNotRunning() => Run(build: false, context =>
    {
        context.Quit();
        context.Session.Tick();
        context.Session.Published.PowerPoint.ShouldBe(PowerPointStatus.NotRunning);
        var clock = Stopwatch.StartNew();
        while (PowerPointProcess.IsRunning() && clock.Elapsed < TimeSpan.FromSeconds(10))
        {
            MessagePump.PumpFor(TimeSpan.FromMilliseconds(200));
        }

        PowerPointProcess.IsRunning().ShouldBeFalse();
    });

    private static void Run(bool build, Action<Context> body)
    {
        ExceptionDispatchInfo? failure = null;
        var thread = new Thread(() =>
        {
            try
            {
                RunOnSta(build, body);
            }
            catch (Exception exception)
            {
                failure = ExceptionDispatchInfo.Capture(exception);
            }
        });
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        thread.Join();
        failure?.Throw();
    }

    private static void RunOnSta(bool build, Action<Context> body)
    {
        if (!PowerPointPresentationSource.IsInstalled)
        {
            Assert.Skip("PowerPoint no está instalado en esta PC.");
        }

        var existing = ActiveObject.Find(ActiveObject.PowerPointProgId) as PowerPointInterop.Application;
        if (existing is not null)
        {
            using var scope = new ComScope();
            if (scope.Track(existing.Presentations).Count > 0)
            {
                ComScope.Release(existing);
                Assert.Skip("Hay presentaciones abiertas en PowerPoint: los tests no tocan el trabajo abierto.");
            }

            ComScope.Release(existing);
            Assert.Skip("PowerPoint ya está abierto: los tests necesitan abrirlo y cerrarlo ellos.");
        }

        using var filter = MessageFilter.Register();
        using var context = new Context(build);
        body(context);
    }

    private sealed class Context : IDisposable
    {
        private readonly ComScope _scope = new();
        private readonly StateStore _state = new(new HostInfo("h_0000000000000000", "Tests", "0.0.0"), TimeProvider.System);
        private readonly ScreenFeed _feed;
        private PowerPointInterop.Application? _application;

        public Context(bool build)
        {
            WorkDirectory = Directory.CreateTempSubdirectory("atril-integration-").FullName;
            Cache = new SlideCache(Path.Combine(WorkDirectory, "slides"));
            _feed = new ScreenFeed(_state, new LiveCaptures(), new NoScreen(), TimeProvider.System);
            _feed.Start();
            Session = new PowerPointSession(_feed, TimeProvider.System, Cache, 1600, NullLogger.Instance);
            var type = Type.GetTypeFromProgID(ActiveObject.PowerPointProgId, throwOnError: true)!;
            _application = (PowerPointInterop.Application)Activator.CreateInstance(type)!;
            ((dynamic)_application).Visible = -1;
            Session.Adopt(_application);
            if (build)
            {
                Presentation = TestPresentation.Build(_scope, _application, Slides, Animated, Hidden, _ => Notes);
            }
        }

        public string WorkDirectory { get; }

        public SlideCache Cache { get; }

        public PowerPointSession Session { get; }

        public PowerPointInterop.Presentation? Presentation { get; }

        public PowerPointInterop.SlideShowView? View { get; private set; }

        public void Start()
        {
            var settings = _scope.Track(Presentation!.SlideShowSettings);
            var window = _scope.Track(settings.Run());
            View = _scope.Track(window.View);
        }

        public bool WaitFor(Func<ShowState?, bool> condition)
        {
            var clock = Stopwatch.StartNew();
            while (clock.Elapsed < TimeSpan.FromSeconds(5))
            {
                Session.Tick();
                if (condition(Session.Published.Show))
                {
                    return true;
                }

                MessagePump.PumpFor(TimeSpan.FromMilliseconds(20));
            }

            return false;
        }

        public bool WaitForImages()
        {
            var clock = Stopwatch.StartNew();
            while (clock.Elapsed < TimeSpan.FromSeconds(120))
            {
                Session.Tick();
                if (Session.Published.Presentation?.ImagesReady == Slides)
                {
                    return true;
                }

                MessagePump.PumpFor(TimeSpan.FromMilliseconds(20));
            }

            return false;
        }

        public void Quit()
        {
            _application?.Quit();
            Session.Dispose();
            _application = null;
            _scope.Dispose();
            GC.Collect();
            GC.WaitForPendingFinalizers();
        }

        public void Dispose()
        {
            try
            {
                if (_application is not null)
                {
                    if (Presentation is not null)
                    {
                        ((dynamic)Presentation).Saved = -1;
                        Presentation.Close();
                    }

                    _application.Quit();
                }
            }
            finally
            {
                _scope.Dispose();
                Session.Dispose();
                _state.Dispose();
                GC.Collect();
                GC.WaitForPendingFinalizers();
                try
                {
                    Directory.Delete(WorkDirectory, recursive: true);
                }
                catch (IOException)
                {
                }
            }
        }
    }

    private sealed class NoScreen : IScreenGrabber
    {
        public string ContentType => LiveCaptures.Jpeg;

        public IScreenFrame? Grab(ScreenTarget target) => null;
    }
}
