using Atril.Core.Presentation;
using Atril.Core.State;
using Atril.PowerPoint.Adapter;
using Microsoft.Extensions.Logging;

namespace Atril.PowerPoint;

public sealed record PowerPointOptions(string CacheDirectory, int ExportWidth);

public sealed class PowerPointPresentationSource : IPresentationSource, IDisposable
{
    private const int KeptPresentations = 10;

    private readonly SlideCache _cache;
    private readonly PowerPointSession _session;
    private readonly StaActor _actor;
    private int _started;

    public PowerPointPresentationSource(StateStore state, TimeProvider time, PowerPointOptions options, ILogger<PowerPointPresentationSource> logger)
    {
        ArgumentNullException.ThrowIfNull(options);
        _cache = new SlideCache(options.CacheDirectory);
        _session = new PowerPointSession(state, time, _cache, options.ExportWidth, logger);
        _actor = new StaActor("Atril PowerPoint", _session.Tick, _session.Dispose, logger);
    }

    public PowerPointDiagnostics Diagnostics => _session.Diagnostics;

    public static bool IsInstalled => Com.ActiveObject.IsRegistered(Com.ActiveObject.PowerPointProgId);

    public void Start()
    {
        if (Interlocked.Exchange(ref _started, 1) == 1)
        {
            return;
        }

        _cache.CleanUp(KeptPresentations);
        _actor.Start();
    }

    public string? FindSlideImage(string presentationId, int index) =>
        index >= 1 && _cache.Exists(presentationId, index) ? _cache.PathFor(presentationId, index) : null;

    public void Prioritize(string presentationId, int index) => _actor.Post(() => _session.Prioritize(presentationId, index));

    public void Regenerate() => _actor.Post(_session.Regenerate);

    public void Dispose() => _actor.Dispose();
}
