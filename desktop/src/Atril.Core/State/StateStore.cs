using Atril.Core.Protocol;

namespace Atril.Core.State;

public sealed record HostContent(PowerPointStatus PowerPoint, PresentationInfo? Presentation, ShowState? Show)
{
    public static HostContent NotRunning { get; } = new(PowerPointStatus.NotRunning, null, null);

    public HostContent WithScreen(string? screen) =>
        Show is { } show && show.Current.Screen != screen
            ? this with { Show = show with { Current = show.Current with { Screen = screen } } }
            : this;
}

public sealed class StateStore : IDisposable
{
    private static readonly TimeSpan CoalesceWindow = TimeSpan.FromMilliseconds(30);

    private readonly HostInfo _host;
    private readonly TimeProvider _time;
    private readonly ITimer _timer;
    private readonly Lock _gate = new();
    private readonly List<Action<StateSnapshot>> _subscribers = [];
    private StateSnapshot _current;
    private HostContent _currentContent;
    private HostContent? _pending;
    private long _lastPublishTimestamp;
    private bool _hasPublished;
    private bool _timerArmed;

    public StateStore(HostInfo host, TimeProvider time)
    {
        ArgumentNullException.ThrowIfNull(host);
        ArgumentNullException.ThrowIfNull(time);
        _host = host;
        _time = time;
        _currentContent = HostContent.NotRunning;
        _current = Stamp(1, _currentContent, time.GetUtcNow());
        _timer = time.CreateTimer(_ => Flush(), null, Timeout.InfiniteTimeSpan, Timeout.InfiniteTimeSpan);
    }

    public StateSnapshot Current
    {
        get
        {
            lock (_gate)
            {
                return _current;
            }
        }
    }

    public void Update(HostContent content)
    {
        ArgumentNullException.ThrowIfNull(content);
        StateSnapshot? published = null;
        Action<StateSnapshot>[] targets = [];

        lock (_gate)
        {
            if (content == (_pending ?? _currentContent))
            {
                return;
            }

            var elapsed = _hasPublished ? _time.GetElapsedTime(_lastPublishTimestamp) : TimeSpan.MaxValue;
            if (!_timerArmed && elapsed >= CoalesceWindow)
            {
                published = Publish(content, _time.GetUtcNow());
                targets = [.. _subscribers];
            }
            else
            {
                _pending = content;
                if (!_timerArmed)
                {
                    _timerArmed = true;
                    var due = CoalesceWindow - elapsed;
                    _timer.Change(due < TimeSpan.Zero ? TimeSpan.Zero : due > CoalesceWindow ? CoalesceWindow : due, Timeout.InfiniteTimeSpan);
                }
            }
        }

        Notify(published, targets);
    }

    public IDisposable Subscribe(Action<StateSnapshot> onPublished)
    {
        ArgumentNullException.ThrowIfNull(onPublished);
        lock (_gate)
        {
            _subscribers.Add(onPublished);
        }

        return new Subscription(this, onPublished);
    }

    public void Dispose() => _timer.Dispose();

    private void Flush()
    {
        StateSnapshot? published = null;
        Action<StateSnapshot>[] targets = [];

        lock (_gate)
        {
            _timerArmed = false;
            var pending = _pending;
            _pending = null;
            if (pending is not null && pending != _currentContent)
            {
                published = Publish(pending, _time.GetUtcNow());
                targets = [.. _subscribers];
            }
        }

        Notify(published, targets);
    }

    private StateSnapshot Publish(HostContent content, DateTimeOffset now)
    {
        _currentContent = content;
        _pending = null;
        _lastPublishTimestamp = _time.GetTimestamp();
        _hasPublished = true;
        _current = Stamp(_current.Revision + 1, content, now);
        return _current;
    }

    private StateSnapshot Stamp(long revision, HostContent content, DateTimeOffset now) =>
        new(ProtocolVersion.Current, revision, now, _host, content.PowerPoint, content.Presentation, content.Show);

    private static void Notify(StateSnapshot? snapshot, Action<StateSnapshot>[] targets)
    {
        if (snapshot is null)
        {
            return;
        }

        foreach (var target in targets)
        {
            target(snapshot);
        }
    }

    private void Unsubscribe(Action<StateSnapshot> onPublished)
    {
        lock (_gate)
        {
            _subscribers.Remove(onPublished);
        }
    }

    private sealed class Subscription(StateStore store, Action<StateSnapshot> onPublished) : IDisposable
    {
        public void Dispose() => store.Unsubscribe(onPublished);
    }
}
