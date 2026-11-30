using System.Diagnostics;
using System.Globalization;
using System.Runtime.InteropServices;
using Atril.Core.Live;
using Atril.Core.Protocol;
using Atril.Core.Show;
using Atril.Core.State;
using Atril.PowerPoint.Com;
using Microsoft.CSharp.RuntimeBinder;
using Microsoft.Extensions.Logging;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.Adapter;

public sealed record PowerPointDiagnostics(bool RunningButNotAttachable, string? Version, TimeSpan? LastExportDuration, int MissingImagesDuringShow);

internal sealed class PowerPointSession : IDisposable
{
    public static readonly TimeSpan ShowPeriod = TimeSpan.FromMilliseconds(250);
    public static readonly TimeSpan IdlePeriod = TimeSpan.FromSeconds(2);
    private static readonly TimeSpan ExportPeriod = TimeSpan.FromMilliseconds(60);
    private static readonly TimeSpan BusyPeriod = TimeSpan.FromSeconds(1);

    private readonly ScreenFeed _feed;
    private readonly TimeProvider _time;
    private readonly SlideCache _cache;
    private readonly int _exportWidth;
    private readonly ILogger _logger;
    private readonly Action<bool>? _attachment;
    private readonly Dictionary<string, int> _regenerations = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<int, int> _failures = [];
    private readonly List<int> _requested = [];
    private PowerPointInterop.Application? _application;
    private bool _owned;
    private bool _clicksSupported = true;
    private PresentationModel? _model;
    private string? _modelKey;
    private string? _modelFullName;
    private ShowTracker? _show;
    private TimeSpan? _lastExportDuration;
    private HostContent _published = HostContent.NotRunning;
    private bool _imagesReadyLogged;
    private string? _version;
    private PowerPointDiagnostics _diagnostics = new(false, null, null, 0);
    private ScreenKey? _screenKey;
    private bool _triggered;

    public PowerPointSession(ScreenFeed feed, TimeProvider time, SlideCache cache, int exportWidth, ILogger logger, Action<bool>? attachment = null)
    {
        _feed = feed;
        _time = time;
        _cache = cache;
        _exportWidth = exportWidth;
        _logger = logger;
        _attachment = attachment;
    }

    public PowerPointDiagnostics Diagnostics => Volatile.Read(ref _diagnostics);

    public HostContent Published => _published;

    public bool Attached => _application is not null;

    public void Adopt(PowerPointInterop.Application application)
    {
        Detach("replaced");
        _application = application;
        _owned = true;
        _version = application.Version;
        PowerPointLog.Attached(_logger, _version);
        _attachment?.Invoke(true);
    }

    public void Nudge() => _triggered = true;

    public TimeSpan Tick()
    {
        if (_application is null && !TryAttach())
        {
            Publish(HostContent.NotRunning, 0);
            return IdlePeriod;
        }

        var started = Stopwatch.GetTimestamp();
        using var scope = new ComScope();
        try
        {
            var reading = Read(scope);
            if (reading is null)
            {
                return IdlePeriod;
            }

            var elapsed = (long)Stopwatch.GetElapsedTime(started).TotalMilliseconds;
            Publish(reading.Content, elapsed, reading.Window);
            if (Export(scope, reading))
            {
                return ExportPeriod;
            }

            return reading.Content.Show is null ? IdlePeriod : ShowPeriod;
        }
        catch (COMException exception)
        {
            return Fail(exception);
        }
        catch (InvalidComObjectException)
        {
            Detach("object released");
            Publish(HostContent.NotRunning, 0);
            return IdlePeriod;
        }
    }

    public void Prioritize(string presentationId, int index)
    {
        if (_model is { } model && model.Id == presentationId && index <= model.Slides.Count && !_requested.Contains(index))
        {
            _requested.Add(index);
        }
    }

    public void Regenerate()
    {
        if (_modelFullName is null || _model is null)
        {
            return;
        }

        PowerPointLog.Regenerating(_logger, _model.Id);
        _regenerations[_modelFullName] = _regenerations.GetValueOrDefault(_modelFullName) + 1;
        _modelKey = null;
    }

    public void Dispose() => Detach("shutdown");

    private bool TryAttach()
    {
        object? instance;
        try
        {
            instance = ActiveObject.Find(ActiveObject.PowerPointProgId);
        }
        catch (COMException)
        {
            instance = null;
        }

        if (instance is not PowerPointInterop.Application application)
        {
            ComScope.Release(instance);
            var running = PowerPointProcess.IsRunning();
            if (running && !_diagnostics.RunningButNotAttachable)
            {
                PowerPointLog.RunningButNotAttachable(_logger);
            }

            UpdateDiagnostics(running, 0);
            return false;
        }

        if (!IsVisible(application))
        {
            ComScope.Release(application);
            UpdateDiagnostics(false, 0);
            return false;
        }

        _application = application;
        _owned = false;
        _version = application.Version;
        PowerPointLog.Attached(_logger, _version);
        UpdateDiagnostics(false, 0);
        _attachment?.Invoke(true);
        return true;
    }

    private Reading? Read(ComScope scope)
    {
        var application = _application!;
        var presentations = scope.Track(application.Presentations);
        if (presentations.Count == 0)
        {
            if (!_owned && !IsVisible(application))
            {
                Detach("closed by the user");
                Publish(HostContent.NotRunning, 0);
                return null;
            }

            _model = null;
            _show = null;
            return new Reading(new HostContent(PowerPointStatus.Connected, null, null), null, null, 0);
        }

        var windows = scope.Track(application.SlideShowWindows);
        var window = windows.Count > 0 ? scope.Track(windows[windows.Count]) : null;
        var presentation = window is not null ? scope.Track(window.Presentation) : ActiveOrFirst(scope, application, presentations);
        var model = EnsureModel(scope, presentation);
        if (window is null)
        {
            _show = null;
            return new Reading(new HostContent(PowerPointStatus.Connected, Info(model), null), presentation, model, 0);
        }

        var view = scope.Track(window.View);
        var status = PowerPointMaps.Status((int)view.State);
        int current;
        ClickProgress? clicks;
        if (status == ShowStatus.Ended && _show is not null && _show.PresentationId == model.Id)
        {
            current = _show.Current;
            clicks = _show.Clicks;
        }
        else
        {
            var slide = scope.Track(view.Slide);
            current = slide.SlideIndex;
            if (model.Slide(current) is { } known && known.Meta.SlideId != slide.SlideID)
            {
                _modelKey = null;
                model = EnsureModel(scope, presentation);
            }

            clicks = ReadClicks(view);
        }

        var tracker = TrackShow(model, current, status, clicks);
        if (tracker.SlideChanged)
        {
            var next = SnapshotBuilder.Show(model, new ShowReading(status, current, clicks, tracker.StartedAt), _ => null).Next?.Index;
            model = PresentationReader.RefreshNotes(scope, presentation, model, next is null ? [current] : [current, next.Value]);
            _model = model;
        }

        var show = SnapshotBuilder.Show(model, new ShowReading(status, current, clicks, tracker.StartedAt), index => ImagePath(model.Id, index));
        var key = new ScreenKey(model.Id, current, clicks?.Done, status);
        var handle = key.Capturable && (key != _screenKey || _triggered) ? (nint)window.HWND : 0;
        return new Reading(new HostContent(PowerPointStatus.Connected, Info(model), show), presentation, model, handle);
    }

    private PresentationModel EnsureModel(ComScope scope, PowerPointInterop.Presentation presentation)
    {
        var regeneration = _modelFullName is null ? 0 : _regenerations.GetValueOrDefault(presentation.FullName);
        var key = PresentationReader.Key(scope, presentation, regeneration, out var fullName, out var file);
        if (_model is not null && key == _modelKey)
        {
            return _model;
        }

        var started = Stopwatch.GetTimestamp();
        var model = PresentationReader.Read(scope, presentation, fullName, file, _regenerations.GetValueOrDefault(fullName));
        _model = model;
        _modelKey = key;
        _modelFullName = fullName;
        _failures.Clear();
        _requested.Clear();
        _imagesReadyLogged = false;
        var elapsed = (long)Stopwatch.GetElapsedTime(started).TotalMilliseconds;
        PowerPointLog.PresentationLoaded(_logger, model.Id, model.Title, model.Slides.Count, elapsed);
        return model;
    }

    private ClickProgress? ReadClicks(PowerPointInterop.SlideShowView view)
    {
        if (!_clicksSupported)
        {
            return null;
        }

        try
        {
            dynamic late = view;
            int index = late.GetClickIndex();
            int count = late.GetClickCount();
            return ClickIndex.Normalize(index, count);
        }
        catch (RuntimeBinderException)
        {
        }
        catch (COMException exception) when (ComErrors.Classify(exception.HResult) == ComFailure.MissingMember)
        {
        }

        _clicksSupported = false;
        PowerPointLog.ClicksUnsupported(_logger);
        return null;
    }

    private ShowTracker TrackShow(PresentationModel model, int current, ShowStatus status, ClickProgress? clicks)
    {
        var now = Stopwatch.GetTimestamp();
        if (_show is null || _show.PresentationId != model.Id)
        {
            _show = new ShowTracker(model.Id, _time.GetUtcNow(), current, status, clicks, now, SlideChanged: true);
            return _show;
        }

        var slideChanged = _show.Current != current;
        var anyChange = slideChanged || _show.Status != status || _show.Clicks != clicks;
        _show = _show with
        {
            Current = current,
            Status = status,
            Clicks = clicks,
            ChangedAt = anyChange ? now : _show.ChangedAt,
            SlideChanged = slideChanged,
        };
        return _show;
    }

    private bool Export(ComScope scope, Reading reading)
    {
        if (reading.Model is not { } model || reading.Presentation is not { } presentation)
        {
            return false;
        }

        var missing = model.Slides.Select(slide => slide.Meta.Index).Where(index => !_cache.Exists(model.Id, index)).ToArray();
        var show = reading.Content.Show;
        UpdateDiagnostics(false, show is null ? 0 : missing.Length);
        if (missing.Length == 0)
        {
            _requested.Clear();
            if (!_imagesReadyLogged)
            {
                _imagesReadyLogged = true;
                PowerPointLog.ImagesReady(_logger, model.Slides.Count, model.Id);
            }

            return false;
        }

        var context = new ExportContext(
            missing,
            ShowOrder(model),
            model.Slides.Where(slide => slide.Meta.Hidden).Select(slide => slide.Meta.Index).ToArray(),
            show is not null,
            show?.Current.Index,
            show?.Next?.Index,
            _show is null ? TimeSpan.MaxValue : Stopwatch.GetElapsedTime(_show.ChangedAt),
            _lastExportDuration,
            _failures,
            _requested);
        if (ExportPlanner.Next(context) is not { } index)
        {
            return false;
        }

        var slides = scope.Track(presentation.Slides);
        var slide = scope.Track(slides[index]);
        var temporary = _cache.TemporaryFor(model.Id, index);
        var height = (int)Math.Round(_exportWidth / model.AspectRatio);
        var started = Stopwatch.GetTimestamp();
        try
        {
            slide.Export(temporary, "PNG", _exportWidth, height);
            _cache.Commit(temporary, model.Id, index);
            _lastExportDuration = Stopwatch.GetElapsedTime(started);
            _requested.Remove(index);
            PowerPointLog.Exported(_logger, index, model.Id, (long)_lastExportDuration.Value.TotalMilliseconds, show is not null);
            return true;
        }
        catch (COMException exception) when (ComErrors.Classify(exception.HResult) is ComFailure.Transient or ComFailure.MissingMember)
        {
            return ExportFailed(index, temporary, exception);
        }
        catch (IOException exception)
        {
            return ExportFailed(index, temporary, exception);
        }
        catch (UnauthorizedAccessException exception)
        {
            return ExportFailed(index, temporary, exception);
        }
    }

    private bool ExportFailed(int index, string temporary, Exception exception)
    {
        SlideCache.Discard(temporary);
        var attempt = _failures.GetValueOrDefault(index) + 1;
        _failures[index] = attempt;
        PowerPointLog.ExportFailed(_logger, index, attempt, exception);
        return false;
    }

    private TimeSpan Fail(COMException exception)
    {
        switch (ComErrors.Classify(exception.HResult))
        {
            case ComFailure.Detached:
                Detach(string.Create(CultureInfo.InvariantCulture, $"HRESULT 0x{exception.HResult:X8}"));
                Publish(HostContent.NotRunning, 0);
                return IdlePeriod;
            case ComFailure.Busy:
                PowerPointLog.Busy(_logger, exception.HResult);
                Publish(_published with { PowerPoint = PowerPointStatus.Busy }, 0);
                return BusyPeriod;
            default:
                PowerPointLog.TransientFailure(_logger, exception.HResult, exception);
                return BusyPeriod;
        }
    }

    private void Publish(HostContent content, long elapsedMilliseconds, nint window = 0)
    {
        var previous = _published.Show;
        _published = content;
        if (content.Show is { } show && (previous is null || previous.Current.Index != show.Current.Index || previous.Status != show.Status))
        {
            PowerPointLog.ShowChanged(_logger, show.Status, show.Current.Index, show.Position, show.Total, elapsedMilliseconds);
        }

        var key = ScreenKey.Of(content);
        if (key == _screenKey && !_triggered)
        {
            _feed.Refresh(content);
            return;
        }

        _screenKey = key;
        _triggered = false;
        _feed.Change(content, key is { Capturable: true } && window != 0 ? ScreenTargets.For(window)?.FitSlide(content.Presentation?.AspectRatio ?? 0) : null);
    }

    private void Detach(string reason)
    {
        var application = _application;
        _application = null;
        _model = null;
        _modelKey = null;
        _modelFullName = null;
        _show = null;
        _clicksSupported = true;
        _owned = false;
        if (application is not null)
        {
            ComScope.Release(application);
            PowerPointLog.Detached(_logger, reason);
            _attachment?.Invoke(false);
        }
    }

    private PresentationInfo Info(PresentationModel model) =>
        new(model.Id, model.Title, model.Slides.Count, model.AspectRatio, model.Slides.Count(slide => _cache.Exists(model.Id, slide.Meta.Index)));

    private string? ImagePath(string presentationId, int index) =>
        _cache.Exists(presentationId, index) ? $"/v1/presentations/{presentationId}/slides/{index.ToString(CultureInfo.InvariantCulture)}.png" : null;

    private void UpdateDiagnostics(bool runningButNotAttachable, int missingDuringShow) =>
        Volatile.Write(ref _diagnostics, new PowerPointDiagnostics(runningButNotAttachable, _version, _lastExportDuration, missingDuringShow));

    private static int[] ShowOrder(PresentationModel model)
    {
        var all = model.Slides.Select(slide => slide.Meta.Index).ToArray();
        return model.Settings.Range switch
        {
            ShowRange.Range => all.Where(index => index >= model.Settings.StartingSlide && index <= model.Settings.EndingSlide).ToArray(),
            ShowRange.Custom => (model.Settings.CustomSlideIds ?? [])
                .Select(id => model.Slides.FirstOrDefault(slide => slide.Meta.SlideId == id)?.Meta.Index ?? 0)
                .Where(index => index > 0)
                .ToArray(),
            _ => all,
        };
    }

    private static PowerPointInterop.Presentation ActiveOrFirst(ComScope scope, PowerPointInterop.Application application, PowerPointInterop.Presentations presentations)
    {
        try
        {
            return scope.Track(application.ActivePresentation);
        }
        catch (COMException exception) when (ComErrors.Classify(exception.HResult) == ComFailure.Transient)
        {
            return scope.Track(presentations[1]);
        }
    }

    private static bool IsVisible(PowerPointInterop.Application application) =>
        !PresentationReader.TryLateBoolean(application, late => late.Visible, out var visible) || visible;

    private sealed record Reading(HostContent Content, PowerPointInterop.Presentation? Presentation, PresentationModel? Model, nint Window);

    private sealed record ShowTracker(string PresentationId, DateTimeOffset StartedAt, int Current, ShowStatus Status, ClickProgress? Clicks, long ChangedAt, bool SlideChanged);
}

internal static class PowerPointProcess
{
    public static bool IsRunning()
    {
        var processes = Process.GetProcessesByName("POWERPNT");
        foreach (var process in processes)
        {
            process.Dispose();
        }

        return processes.Length > 0;
    }
}
