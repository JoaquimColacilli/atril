using Atril.Core.Live;
using Atril.Core.Presentation;
using Atril.Core.State;
using Atril.PowerPoint.Adapter;
using Microsoft.Extensions.Logging;

namespace Atril.PowerPoint;

public sealed record PowerPointOptions(string CacheDirectory, int ExportWidth);

public sealed class PowerPointPresentationSource : IPresentationSource, IDisposable
{
    private const int KeptPresentations = 10;
    private static readonly TimeSpan EventSettle = TimeSpan.FromMilliseconds(40);

    private readonly SlideCache _cache;
    private readonly ScreenFeed _feed;
    private readonly PowerPointEvents _events;
    private readonly PowerPointSession _session;
    private readonly StaActor _actor;
    private int _started;

    public PowerPointPresentationSource(
        StateStore state,
        TimeProvider time,
        PowerPointOptions options,
        LiveCaptures captures,
        IScreenGrabber grabber,
        ILogger<PowerPointPresentationSource> logger)
    {
        ArgumentNullException.ThrowIfNull(options);
        _cache = new SlideCache(options.CacheDirectory);
        _feed = new ScreenFeed(state, captures, grabber, time);
        _events = new PowerPointEvents(Nudge, logger);
        _session = new PowerPointSession(_feed, time, _cache, options.ExportWidth, logger, Follow);
        _actor = new StaActor("Atril PowerPoint", _session.Tick, _session.Dispose, logger);
    }

    public PowerPointDiagnostics Diagnostics => _session.Diagnostics;

    public int EventsReceived => _events.Received;

    public static bool IsInstalled => Com.ActiveObject.IsRegistered(Com.ActiveObject.PowerPointProgId);

    public void Start()
    {
        if (Interlocked.Exchange(ref _started, 1) == 1)
        {
            return;
        }

        _cache.CleanUp(KeptPresentations);
        _feed.Start();
        _events.Start();
        _actor.Start();
    }

    public string? FindSlideImage(string presentationId, int index) =>
        index >= 1 && _cache.Exists(presentationId, index) ? _cache.PathFor(presentationId, index) : null;

    public void Prioritize(string presentationId, int index) => _actor.Post(() => _session.Prioritize(presentationId, index));

    public void Regenerate() => _actor.Post(_session.Regenerate);

    public void Dispose()
    {
        _actor.Dispose();
        _events.Dispose();
        _feed.Dispose();
    }

    private void Nudge()
    {
        _actor.Post(_session.Nudge);
        _actor.Soon(EventSettle);
    }

    private void Follow(bool attached)
    {
        if (attached)
        {
            _events.Attach();
        }
        else
        {
            _events.Detach();
        }
    }
}
