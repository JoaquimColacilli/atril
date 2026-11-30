using System.Diagnostics;
using System.Globalization;
using System.Runtime.InteropServices;
using System.Text;
using Atril.Core.Live;
using Atril.Core.Protocol;
using Atril.Core.State;
using Atril.PowerPoint.Adapter;
using Atril.PowerPoint.Com;
using Microsoft.Extensions.Logging;
using Microsoft.Win32;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.SelfTest;

public sealed record SelfTestStep(string Name, bool Ok, long ElapsedMs, string Detail);

public sealed record SelfTestReport(int ExitCode, string PowerPointVersion, string PowerPointBitness, int EventsReceived, IReadOnlyList<SelfTestStep> Steps)
{
    public const int AllPassed = 0;
    public const int SomeFailed = 1;
    public const int NotInstalled = 2;
    public const int PresentationsOpen = 3;
    public const int AtrilRunning = 4;

    public string ToText(string atrilVersion)
    {
        var builder = new StringBuilder();
        builder.AppendLine(CultureInfo.InvariantCulture, $"Autoprueba de Atril {atrilVersion} · {DateTimeOffset.Now:yyyy-MM-dd HH:mm:ss zzz}");
        builder.AppendLine(CultureInfo.InvariantCulture, $"Windows {Environment.OSVersion.Version} · {(Environment.Is64BitOperatingSystem ? "64" : "32")} bits");
        builder.AppendLine(CultureInfo.InvariantCulture, $"PowerPoint {PowerPointVersion} · {PowerPointBitness}");
        builder.AppendLine(CultureInfo.InvariantCulture, $"Eventos del show recibidos (NextSlide, NextClick, OnNext, OnPrevious): {EventsReceived}");
        builder.AppendLine(CultureInfo.InvariantCulture, $"Resultado: {(ExitCode == AllPassed ? "OK" : "FALLA")} (código {ExitCode})");
        builder.AppendLine();
        foreach (var step in Steps)
        {
            builder.AppendLine(CultureInfo.InvariantCulture, $"{(step.Ok ? "OK   " : "FALLA")} {step.Name} · {step.ElapsedMs} ms{(step.Detail.Length == 0 ? string.Empty : " · " + step.Detail)}");
        }

        return builder.ToString();
    }
}

public interface ISelfTestUser
{
    void AskToClosePowerPoint();
}

public sealed record SelfTestOptions(bool AtrilRunning);

public static class PowerPointSelfTest
{
    private const int MsoTrue = -1;
    private const int SlideCount = 6;
    private const int AnimatedSlide = 3;
    private const int HiddenSlide = 5;
    private const int ExportWidth = 1600;
    private const int BarInset = 2;
    private const int MeasuredRounds = 3;
    private const int CpuMeanBudget = 2;
    private const int CpuPeakBudget = 15;
    private static readonly TimeSpan StepTimeout = TimeSpan.FromSeconds(5);
    private static readonly TimeSpan SettleWatch = TimeSpan.FromSeconds(2);
    private static readonly TimeSpan ClickPause = TimeSpan.FromSeconds(1);
    private static readonly TimeSpan CpuSample = TimeSpan.FromMilliseconds(100);

    public static readonly string FirstNotes = "Saludo y bienvenida.\nLeer Juan 3:16 despacio: ¿qué significa «de tal manera»?\nGracias 🙌";

    public static SelfTestReport Run(SelfTestOptions options, ISelfTestUser user, IScreenGrabber grabber, ILogger logger)
    {
        ArgumentNullException.ThrowIfNull(options);
        SelfTestReport? report = null;
        var thread = new Thread(() => report = RunOnSta(options, user, grabber, logger)) { Name = "Atril self-test" };
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        thread.Join();
        return report!;
    }

    private static SelfTestReport RunOnSta(SelfTestOptions options, ISelfTestUser user, IScreenGrabber grabber, ILogger logger)
    {
        var steps = new List<SelfTestStep>();
        using var filter = MessageFilter.Register();
        if (!ActiveObject.IsRegistered(ActiveObject.PowerPointProgId))
        {
            steps.Add(new SelfTestStep("PowerPoint instalado", false, 0, "No está registrado PowerPoint.Application"));
            return new SelfTestReport(SelfTestReport.NotInstalled, "-", "-", 0, steps);
        }

        if (options.AtrilRunning)
        {
            steps.Add(new SelfTestStep("Atril cerrado", false, 0, "Salí de Atril desde la bandeja y volvé a correr la autoprueba"));
            return new SelfTestReport(SelfTestReport.AtrilRunning, "-", Bitness(), 0, steps);
        }

        var clock = Stopwatch.StartNew();
        var existing = ActiveObject.Find(ActiveObject.PowerPointProgId) as PowerPointInterop.Application;
        PowerPointInterop.Application application;
        var owned = existing is null;
        if (existing is not null)
        {
            using var scope = new ComScope();
            if (scope.Track(existing.Presentations).Count > 0)
            {
                ComScope.Release(existing);
                steps.Add(new SelfTestStep("Sin presentaciones abiertas", false, 0, "Hay presentaciones abiertas: no se tocó nada"));
                return new SelfTestReport(SelfTestReport.PresentationsOpen, "-", Bitness(), 0, steps);
            }

            application = existing;
            steps.Add(new SelfTestStep("Enganche a PowerPoint abierto (ROT)", true, clock.ElapsedMilliseconds, string.Empty));
        }
        else
        {
            var type = Type.GetTypeFromProgID(ActiveObject.PowerPointProgId, throwOnError: true)!;
            application = (PowerPointInterop.Application)Activator.CreateInstance(type)!;
            ((dynamic)application).Visible = MsoTrue;
            steps.Add(new SelfTestStep("Abrir PowerPoint", true, clock.ElapsedMilliseconds, string.Empty));
        }

        var version = Safe(() => application.Version) ?? "-";
        var workDirectory = Directory.CreateTempSubdirectory("atril-selftest-").FullName;
        using var state = new StateStore(new HostInfo("h_0000000000000000", "Autoprueba", "0.0.0"), TimeProvider.System);
        using var feed = new ScreenFeed(state, new LiveCaptures(), grabber, TimeProvider.System);
        feed.Start();
        var cache = new SlideCache(Path.Combine(workDirectory, "slides"));
        var session = new PowerPointSession(feed, TimeProvider.System, cache, ExportWidth, logger);
        var counter = new EventCounter(session.Nudge);
        session.Adopt(application);
        var subscribed = Subscribe(application, counter, steps);
        try
        {
            RunScenario(application, new Scenario(session, cache, state, grabber), steps);
        }
        catch (COMException exception)
        {
            steps.Add(new SelfTestStep("Escenario", false, 0, string.Create(CultureInfo.InvariantCulture, $"HRESULT 0x{exception.HResult:X8}: {exception.Message}")));
        }
        finally
        {
            if (subscribed)
            {
                Unsubscribe(application, counter);
            }
        }

        Close(application, session, owned, user, steps);
        TryDelete(workDirectory);
        var failed = steps.Any(step => !step.Ok);
        return new SelfTestReport(failed ? SelfTestReport.SomeFailed : SelfTestReport.AllPassed, version, Bitness(), counter.Count, steps);
    }

    private static void RunScenario(PowerPointInterop.Application application, Scenario scenario, List<SelfTestStep> steps)
    {
        var session = scenario.Session;
        var cache = scenario.Cache;
        using var scope = new ComScope();
        var clock = Stopwatch.StartNew();
        var presentation = TestPresentation.Build(scope, application, SlideCount, AnimatedSlide, HiddenSlide, index => index == 1 ? FirstNotes : $"Notas de la diapositiva {index}");
        steps.Add(new SelfTestStep("Crear presentación de prueba", true, clock.ElapsedMilliseconds, $"{SlideCount} diapositivas, la {AnimatedSlide} con 3 animaciones, la {HiddenSlide} oculta"));

        clock.Restart();
        session.Tick();
        var info = session.Published.Presentation;
        var slides = scope.Track(presentation.Slides);
        var notes = PresentationReader.Notes(scope, scope.Track(slides[1]));
        var metadataOk = info is { SlideCount: SlideCount } && Math.Abs(info.AspectRatio - 1.7778) < 0.001 && notes == FirstNotes;
        steps.Add(new SelfTestStep("Leer metadatos y notas", metadataOk, clock.ElapsedMilliseconds, info is null ? "sin presentación" : $"{info.SlideCount} diapositivas, aspecto {info.AspectRatio.ToString(CultureInfo.InvariantCulture)}, notas {(notes == FirstNotes ? "iguales" : "distintas")}"));

        clock.Restart();
        var ready = WaitFor(session, () => session.Published.Presentation?.ImagesReady == SlideCount, TimeSpan.FromSeconds(120));
        var size = ready ? PngSize(cache.PathFor(session.Published.Presentation!.Id, 1)) : "-";
        steps.Add(new SelfTestStep("Exportar las imágenes", ready && size == "1600×900", clock.ElapsedMilliseconds, $"{session.Published.Presentation?.ImagesReady ?? 0} de {SlideCount}, {size}, promedio {(ready ? clock.ElapsedMilliseconds / SlideCount : 0)} ms"));

        clock.Restart();
        var settings = scope.Track(presentation.SlideShowSettings);
        var window = scope.Track(settings.Run());
        var view = scope.Track(window.View);
        var running = WaitFor(session, () => session.Published.Show is { Status: ShowStatus.Running, Position: 1, Total: SlideCount - 1 }, StepTimeout);
        steps.Add(new SelfTestStep("Iniciar el show", running, clock.ElapsedMilliseconds, Describe(session)));
        var aspectRatio = session.Published.Presentation?.AspectRatio ?? 0;
        steps.Add(CaptureWindow(scenario.Grabber, (nint)window.HWND, aspectRatio));
        steps.Add(CropCapture(scenario.Grabber, (nint)window.HWND, aspectRatio));

        clock.Restart();
        view.Next();
        var advanced = WaitFor(session, () => session.Published.Show?.Current.Index == 2, StepTimeout);
        steps.Add(new SelfTestStep("Avanzar (View.Next)", advanced, clock.ElapsedMilliseconds, $"en el host se suma hasta {PowerPointSession.ShowPeriod.TotalMilliseconds.ToString(CultureInfo.InvariantCulture)} ms de reconciliación"));

        clock.Restart();
        ((dynamic)view).GotoSlide(AnimatedSlide);
        var before = WaitFor(session, () => session.Published.Show?.Current is { Index: AnimatedSlide, Clicks: { Done: 0, Total: 3 } }, StepTimeout);
        view.Next();
        var after = WaitFor(session, () => session.Published.Show?.Current is { Index: AnimatedSlide, Clicks: { Done: 1, Total: 3 } }, StepTimeout);
        steps.Add(new SelfTestStep("Clics de animación", before && after, clock.ElapsedMilliseconds, Describe(session)));
        steps.Add(LiveClick(session, scenario.State, view));
        steps.Add(CpuDuringClicks(session, view));

        clock.Restart();
        ((dynamic)view).GotoSlide(HiddenSlide);
        var hidden = WaitFor(session, () => session.Published.Show?.Current is { Index: HiddenSlide, Hidden: true } && session.Published.Show.Position is null, StepTimeout);
        steps.Add(new SelfTestStep("Diapositiva oculta", hidden, clock.ElapsedMilliseconds, Describe(session)));

        clock.Restart();
        view.State = PowerPointInterop.PpSlideShowState.ppSlideShowBlackScreen;
        var black = WaitFor(session, () => session.Published.Show?.Status == ShowStatus.Black, StepTimeout);
        steps.Add(new SelfTestStep("Pantalla negra", black, clock.ElapsedMilliseconds, string.Empty));

        clock.Restart();
        view.State = PowerPointInterop.PpSlideShowState.ppSlideShowWhiteScreen;
        var white = WaitFor(session, () => session.Published.Show?.Status == ShowStatus.White, StepTimeout);
        view.State = PowerPointInterop.PpSlideShowState.ppSlideShowRunning;
        steps.Add(new SelfTestStep("Pantalla blanca", white, clock.ElapsedMilliseconds, string.Empty));

        clock.Restart();
        var exportSlide = scope.Track(slides[2]);
        var temporary = Path.Combine(Path.GetTempPath(), $"atril-selftest-{Guid.NewGuid():N}.png");
        exportSlide.Export(temporary, "PNG", ExportWidth, 900);
        var duringShow = clock.ElapsedMilliseconds;
        SlideCache.Discard(temporary);
        steps.Add(new SelfTestStep("Exportar con el show abierto", true, duringShow, duringShow < ExportPlanner.FastEnoughDuringShow.TotalMilliseconds ? "el host puede exportar la actual y la siguiente durante el show" : "el host no va a exportar durante el show"));

        clock.Restart();
        ((dynamic)view).GotoSlide(SlideCount);
        var last = WaitFor(session, () => session.Published.Show is { Current.Index: SlideCount, Next: null }, StepTimeout);
        steps.Add(new SelfTestStep("Última diapositiva", last, clock.ElapsedMilliseconds, Describe(session)));

        clock.Restart();
        view.Next();
        var ended = WaitFor(session, () => session.Published.Show is null or { Status: ShowStatus.Ended }, StepTimeout);
        steps.Add(new SelfTestStep("Fin del show", ended, clock.ElapsedMilliseconds, session.Published.Show is null ? "el show se cerró sin pantalla negra final" : "pantalla negra final"));

        clock.Restart();
        if (session.Published.Show is not null)
        {
            Safe(view.Exit);
        }

        var exited = WaitFor(session, () => session.Published.Show is null, StepTimeout);
        steps.Add(new SelfTestStep("Salir del show", exited, clock.ElapsedMilliseconds, string.Empty));

        clock.Restart();
        ((dynamic)presentation).Saved = MsoTrue;
        presentation.Close();
        var closed = WaitFor(session, () => session.Published.Presentation is null, StepTimeout);
        steps.Add(new SelfTestStep("Cerrar la presentación", closed, clock.ElapsedMilliseconds, string.Empty));
    }

    private static void Close(PowerPointInterop.Application application, PowerPointSession session, bool owned, ISelfTestUser user, List<SelfTestStep> steps)
    {
        var clock = Stopwatch.StartNew();
        if (owned)
        {
            Safe(application.Quit);
        }

        session.Dispose();
        GC.Collect();
        GC.WaitForPendingFinalizers();
        if (!owned)
        {
            user.AskToClosePowerPoint();
            clock.Restart();
        }

        var limit = owned ? TimeSpan.FromSeconds(10) : TimeSpan.FromSeconds(60);
        var exited = false;
        while (clock.Elapsed < limit)
        {
            if (!PowerPointProcess.IsRunning())
            {
                exited = true;
                break;
            }

            MessagePump.PumpFor(TimeSpan.FromMilliseconds(200));
        }

        steps.Add(new SelfTestStep(owned ? "Cerrar PowerPoint" : "Cerrar PowerPoint con la X", exited, clock.ElapsedMilliseconds, exited ? "POWERPNT.EXE terminó" : "POWERPNT.EXE sigue vivo"));
    }

    private static bool WaitFor(PowerPointSession session, Func<bool> condition, TimeSpan timeout)
    {
        var clock = Stopwatch.StartNew();
        while (clock.Elapsed < timeout)
        {
            session.Tick();
            if (condition())
            {
                return true;
            }

            MessagePump.PumpFor(TimeSpan.FromMilliseconds(20));
        }

        return false;
    }

    private static string Describe(PowerPointSession session) =>
        session.Published.Show is { } show
            ? string.Create(CultureInfo.InvariantCulture, $"{show.Status}, diapositiva {show.Current.Index}, posición {show.Position?.ToString(CultureInfo.InvariantCulture) ?? "-"} de {show.Total}, clics {show.Current.Clicks?.Done.ToString(CultureInfo.InvariantCulture) ?? "-"}/{show.Current.Clicks?.Total.ToString(CultureInfo.InvariantCulture) ?? "-"}, siguiente {show.Next?.Index.ToString(CultureInfo.InvariantCulture) ?? "-"}")
            : "sin show";

    private static string PngSize(string path)
    {
        using var stream = File.OpenRead(path);
        Span<byte> header = stackalloc byte[24];
        if (stream.Read(header) != 24)
        {
            return "-";
        }

        var width = (header[16] << 24) | (header[17] << 16) | (header[18] << 8) | header[19];
        var height = (header[20] << 24) | (header[21] << 16) | (header[22] << 8) | header[23];
        return string.Create(CultureInfo.InvariantCulture, $"{width}×{height}");
    }

    private static SelfTestStep CaptureWindow(IScreenGrabber grabber, nint window, double aspectRatio)
    {
        const string Name = "Captura de la ventana del show";
        var clock = Stopwatch.StartNew();
        if (ScreenTargets.For(window)?.FitSlide(aspectRatio) is not { } target)
        {
            return new SelfTestStep(Name, false, clock.ElapsedMilliseconds, "no se pudo leer el rectángulo de la ventana del show");
        }

        using var frame = grabber.Grab(target);
        var grabbed = clock.ElapsedMilliseconds;
        var encoded = frame?.Encode();
        var encodedIn = clock.ElapsedMilliseconds - grabbed;
        var detail = string.Create(
            CultureInfo.InvariantCulture,
            $"{target.Width}×{target.Height} en ({target.Left}, {target.Top}); captura {grabbed} ms, JPEG {encodedIn} ms, {(encoded?.Length ?? 0) / 1024} KB");
        var problem = frame switch
        {
            null => "; la captura falló",
            { Blank: true } => "; salió negra: hace falta Desktop Duplication",
            _ => string.Empty,
        };
        return new SelfTestStep(Name, frame is { Blank: false } && encoded is not null, clock.ElapsedMilliseconds, detail + problem);
    }

    private static SelfTestStep CropCapture(IScreenGrabber grabber, nint window, double aspectRatio)
    {
        const string Name = "Recorte de la captura a la diapositiva";
        var clock = Stopwatch.StartNew();
        if (!double.IsFinite(aspectRatio) || aspectRatio <= 0)
        {
            return new SelfTestStep(Name, false, clock.ElapsedMilliseconds, "la presentación no informó su proporción");
        }

        if (ScreenTargets.For(window) is not { } whole)
        {
            return new SelfTestStep(Name, false, clock.ElapsedMilliseconds, "no se pudo leer el rectángulo de la ventana del show");
        }

        var slide = whole.FitSlide(aspectRatio);
        var size = string.Create(CultureInfo.InvariantCulture, $"{slide.Width}×{slide.Height} de {whole.Width}×{whole.Height}");
        if (slide == whole)
        {
            return new SelfTestStep(Name, true, clock.ElapsedMilliseconds, size + ": la ventana tiene el aspecto de la diapositiva, no hay barras");
        }

        var barsBlack = Bars(whole, slide).All(bar =>
        {
            using var frame = grabber.Grab(bar);
            return frame is { Blank: true };
        });
        using var inside = grabber.Grab(slide);
        var slideVisible = inside is { Blank: false };
        var problem = (barsBlack, slideVisible) switch
        {
            (true, true) => "; barras negras afuera y la diapositiva adentro",
            (true, false) => "; la diapositiva salió negra",
            _ => "; las barras no son negras: el recorte no coincide con la diapositiva",
        };
        return new SelfTestStep(Name, barsBlack && slideVisible, clock.ElapsedMilliseconds, size + problem);
    }

    private static IEnumerable<ScreenTarget> Bars(ScreenTarget whole, ScreenTarget slide)
    {
        var bars = slide.Width < whole.Width
            ? new[]
            {
                whole with { Width = slide.Left - whole.Left - BarInset },
                whole with { Left = slide.Left + slide.Width + BarInset, Width = whole.Left + whole.Width - (slide.Left + slide.Width) - BarInset },
            }
            : new[]
            {
                whole with { Height = slide.Top - whole.Top - BarInset },
                whole with { Top = slide.Top + slide.Height + BarInset, Height = whole.Top + whole.Height - (slide.Top + slide.Height) - BarInset },
            };
        return bars.Where(bar => bar.Width > 0 && bar.Height > 0);
    }

    private static SelfTestStep LiveClick(PowerPointSession session, StateStore state, PowerPointInterop.SlideShowView view)
    {
        var before = state.Current.Show?.Current.Screen;
        var clock = Stopwatch.StartNew();
        view.Next();
        var arrived = WaitFor(session, () => state.Current.Show?.Current.Screen is { } screen && screen != before, StepTimeout);
        var first = clock.ElapsedMilliseconds;
        var last = first;
        var screen = state.Current.Show?.Current.Screen;
        while (arrived && clock.Elapsed < TimeSpan.FromMilliseconds(first) + SettleWatch)
        {
            session.Tick();
            MessagePump.PumpFor(TimeSpan.FromMilliseconds(20));
            if (state.Current.Show?.Current.Screen is { } current && current != screen)
            {
                screen = current;
                last = clock.ElapsedMilliseconds;
            }
        }

        return new SelfTestStep(
            "Vista en vivo después de un clic",
            arrived,
            clock.ElapsedMilliseconds,
            arrived ? $"primera captura a los {first} ms, imagen quieta a los {last} ms" : "no llegó ninguna captura");
    }

    private static SelfTestStep CpuDuringClicks(PowerPointSession session, PowerPointInterop.SlideShowView view)
    {
        var clock = Stopwatch.StartNew();
        ClickRound(session, view, meter: null);
        using var atril = new CpuMeter(Process.GetCurrentProcess());
        using var powerPoint = CpuMeter.ForPowerPoint();
        for (var round = 0; round < MeasuredRounds; round++)
        {
            ClickRound(session, view, atril, powerPoint);
        }

        var ok = atril.Mean < CpuMeanBudget && atril.Peak < CpuPeakBudget;
        var detail = string.Create(
            CultureInfo.InvariantCulture,
            $"{MeasuredRounds * 4} cambios: Atril media {atril.Mean:0.0} % y pico {atril.Peak:0.0} % (presupuesto < {CpuMeanBudget} % y < {CpuPeakBudget} %); PowerPoint media {powerPoint?.Mean ?? 0:0.0} % y pico {powerPoint?.Peak ?? 0:0.0} %; {Environment.ProcessorCount} núcleos");
        return new SelfTestStep("CPU durante clics con captura", ok, clock.ElapsedMilliseconds, detail);
    }

    private static void ClickRound(PowerPointSession session, PowerPointInterop.SlideShowView view, CpuMeter? meter, CpuMeter? other = null)
    {
        ((dynamic)view).GotoSlide(AnimatedSlide);
        Observe(session, ClickPause, meter, other);
        for (var click = 0; click < 3; click++)
        {
            view.Next();
            Observe(session, ClickPause, meter, other);
        }
    }

    private static void Observe(PowerPointSession session, TimeSpan duration, CpuMeter? meter, CpuMeter? other)
    {
        var clock = Stopwatch.StartNew();
        var nextTick = TimeSpan.Zero;
        while (clock.Elapsed < duration)
        {
            if (clock.Elapsed >= nextTick)
            {
                session.Tick();
                nextTick = clock.Elapsed + PowerPointSession.ShowPeriod;
            }

            MessagePump.PumpFor(CpuSample);
            meter?.Sample();
            other?.Sample();
        }
    }

    private static bool Subscribe(PowerPointInterop.Application application, EventCounter counter, List<SelfTestStep> steps)
    {
        try
        {
            application.SlideShowNextSlide += counter.OnSlide;
            application.SlideShowNextClick += counter.OnClick;
            application.SlideShowOnNext += counter.OnSlide;
            application.SlideShowOnPrevious += counter.OnSlide;
            return true;
        }
        catch (COMException exception)
        {
            steps.Add(new SelfTestStep("Suscribir eventos", false, 0, string.Create(CultureInfo.InvariantCulture, $"HRESULT 0x{exception.HResult:X8}")));
            return false;
        }
        catch (InvalidCastException exception)
        {
            steps.Add(new SelfTestStep("Suscribir eventos", false, 0, exception.Message));
            return false;
        }
    }

    private static string Bitness()
    {
        if (!ActiveObjectRegistry.TryLocalServer(out var path))
        {
            return "bitness desconocida";
        }

        return path.Contains("(x86)", StringComparison.OrdinalIgnoreCase) || !Environment.Is64BitOperatingSystem ? "32 bits" : "64 bits";
    }

    private static T? Safe<T>(Func<T> action)
    {
        try
        {
            return action();
        }
        catch (COMException)
        {
            return default;
        }
    }

    private static void Safe(Action action)
    {
        try
        {
            action();
        }
        catch (COMException)
        {
        }
    }

    private static void TryDelete(string directory)
    {
        try
        {
            Directory.Delete(directory, recursive: true);
        }
        catch (IOException)
        {
        }
        catch (UnauthorizedAccessException)
        {
        }
    }

    private static void Unsubscribe(PowerPointInterop.Application application, EventCounter counter)
    {
        Safe(() => application.SlideShowNextSlide -= counter.OnSlide);
        Safe(() => application.SlideShowNextClick -= counter.OnClick);
        Safe(() => application.SlideShowOnNext -= counter.OnSlide);
        Safe(() => application.SlideShowOnPrevious -= counter.OnSlide);
    }

    private sealed record Scenario(PowerPointSession Session, SlideCache Cache, StateStore State, IScreenGrabber Grabber);

    private sealed class EventCounter(Action nudge)
    {
        private int _count;

        public int Count => Volatile.Read(ref _count);

        public void OnSlide(PowerPointInterop.SlideShowWindow window)
        {
            Interlocked.Increment(ref _count);
            ComScope.Release(window);
            nudge();
        }

        public void OnClick(PowerPointInterop.SlideShowWindow window, PowerPointInterop.Effect effect)
        {
            ComScope.Release(effect);
            OnSlide(window);
        }
    }

    private sealed class CpuMeter : IDisposable
    {
        private readonly Process _process;
        private readonly Stopwatch _clock = Stopwatch.StartNew();
        private readonly TimeSpan _start;
        private TimeSpan _lastCpu;
        private TimeSpan _lastWall;

        public CpuMeter(Process process)
        {
            _process = process;
            _start = process.TotalProcessorTime;
            _lastCpu = _start;
        }

        public double Peak { get; private set; }

        public double Mean => Percent(_process.TotalProcessorTime - _start, _clock.Elapsed);

        public static CpuMeter? ForPowerPoint()
        {
            var processes = Process.GetProcessesByName("POWERPNT");
            foreach (var extra in processes.Skip(1))
            {
                extra.Dispose();
            }

            return processes.Length == 0 ? null : new CpuMeter(processes[0]);
        }

        public void Sample()
        {
            var cpu = _process.TotalProcessorTime;
            var wall = _clock.Elapsed;
            if (wall > _lastWall)
            {
                Peak = Math.Max(Peak, Percent(cpu - _lastCpu, wall - _lastWall));
            }

            _lastCpu = cpu;
            _lastWall = wall;
        }

        public void Dispose() => _process.Dispose();

        private static double Percent(TimeSpan cpu, TimeSpan wall) =>
            wall <= TimeSpan.Zero ? 0 : cpu.TotalMilliseconds / (wall.TotalMilliseconds * Environment.ProcessorCount) * 100;
    }
}

internal static class ActiveObjectRegistry
{
    public static bool TryLocalServer(out string path)
    {
        path = string.Empty;
        using var progId = Registry.ClassesRoot.OpenSubKey(@"PowerPoint.Application\CLSID");
        if (progId?.GetValue(null) is not string clsid)
        {
            return false;
        }

        using var server = Registry.ClassesRoot.OpenSubKey($@"CLSID\{clsid}\LocalServer32");
        if (server?.GetValue(null) is not string value)
        {
            return false;
        }

        path = value;
        return true;
    }
}
