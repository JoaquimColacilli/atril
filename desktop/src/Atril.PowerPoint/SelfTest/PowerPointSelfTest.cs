using System.Diagnostics;
using System.Globalization;
using System.Runtime.InteropServices;
using System.Text;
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
        builder.AppendLine(CultureInfo.InvariantCulture, $"Eventos SlideShowNextSlide recibidos: {EventsReceived}");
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
    private static readonly TimeSpan StepTimeout = TimeSpan.FromSeconds(5);

    public static readonly string FirstNotes = "Saludo y bienvenida.\nLeer Juan 3:16 despacio: ¿qué significa «de tal manera»?\nGracias 🙌";

    public static SelfTestReport Run(SelfTestOptions options, ISelfTestUser user, ILogger logger)
    {
        ArgumentNullException.ThrowIfNull(options);
        SelfTestReport? report = null;
        var thread = new Thread(() => report = RunOnSta(options, user, logger)) { Name = "Atril self-test" };
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        thread.Join();
        return report!;
    }

    private static SelfTestReport RunOnSta(SelfTestOptions options, ISelfTestUser user, ILogger logger)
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
        var counter = new EventCounter();
        var workDirectory = Directory.CreateTempSubdirectory("atril-selftest-").FullName;
        using var state = new StateStore(new HostInfo("h_0000000000000000", "Autoprueba", "0.0.0"), TimeProvider.System);
        var cache = new SlideCache(Path.Combine(workDirectory, "slides"));
        var session = new PowerPointSession(state, TimeProvider.System, cache, ExportWidth, logger);
        session.Adopt(application);
        var subscribed = Subscribe(application, counter, steps);
        try
        {
            RunScenario(application, session, cache, steps);
        }
        catch (COMException exception)
        {
            steps.Add(new SelfTestStep("Escenario", false, 0, string.Create(CultureInfo.InvariantCulture, $"HRESULT 0x{exception.HResult:X8}: {exception.Message}")));
        }
        finally
        {
            if (subscribed)
            {
                Safe(() => application.SlideShowNextSlide -= counter.OnNextSlide);
            }
        }

        Close(application, session, owned, user, steps);
        TryDelete(workDirectory);
        var failed = steps.Any(step => !step.Ok);
        return new SelfTestReport(failed ? SelfTestReport.SomeFailed : SelfTestReport.AllPassed, version, Bitness(), counter.Count, steps);
    }

    private static void RunScenario(PowerPointInterop.Application application, PowerPointSession session, SlideCache cache, List<SelfTestStep> steps)
    {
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

    private static bool Subscribe(PowerPointInterop.Application application, EventCounter counter, List<SelfTestStep> steps)
    {
        try
        {
            application.SlideShowNextSlide += counter.OnNextSlide;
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

    private sealed class EventCounter
    {
        private int _count;

        public int Count => Volatile.Read(ref _count);

        public void OnNextSlide(PowerPointInterop.SlideShowWindow window)
        {
            Interlocked.Increment(ref _count);
            ComScope.Release(window);
        }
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
