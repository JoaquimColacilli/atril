using Atril.Core.State;

namespace Atril.Core.Live;

public sealed class ScreenFeed : IDisposable
{
    private readonly StateStore _state;
    private readonly LiveCaptures _captures;
    private readonly IScreenGrabber _grabber;
    private readonly TimeProvider _time;
    private readonly CaptureSchedule _schedule;
    private readonly long _origin;
    private readonly Lock _gate = new();
    private readonly AutoResetEvent _wake = new(false);
    private readonly Thread _thread;
    private HostContent _content = HostContent.NotRunning;
    private ScreenTarget? _target;
    private string? _screen;
    private volatile bool _stopping;
    private int _started;

    public ScreenFeed(StateStore state, LiveCaptures captures, IScreenGrabber grabber, TimeProvider time, CaptureTimings? timings = null)
    {
        ArgumentNullException.ThrowIfNull(state);
        ArgumentNullException.ThrowIfNull(captures);
        ArgumentNullException.ThrowIfNull(grabber);
        ArgumentNullException.ThrowIfNull(time);
        _state = state;
        _captures = captures;
        _grabber = grabber;
        _time = time;
        _schedule = new CaptureSchedule(timings ?? CaptureTimings.Default);
        _origin = time.GetTimestamp();
        _thread = new Thread(Run)
        {
            IsBackground = true,
            Name = "Atril captura",
            Priority = ThreadPriority.BelowNormal,
        };
    }

    public void Start()
    {
        if (Interlocked.Exchange(ref _started, 1) == 0)
        {
            _thread.Start();
        }
    }

    public void Change(HostContent content, ScreenTarget? target)
    {
        ArgumentNullException.ThrowIfNull(content);
        HostContent? publish = null;
        lock (_gate)
        {
            _content = content;
            _target = target;
            if (target is null || content.Show is null)
            {
                _schedule.Stop();
                _screen = null;
                publish = content.WithScreen(null);
            }
            else
            {
                _schedule.Trigger(Now());
            }
        }

        if (publish is null)
        {
            _wake.Set();
        }
        else
        {
            _state.Update(publish);
        }
    }

    public void Refresh(HostContent content)
    {
        ArgumentNullException.ThrowIfNull(content);
        HostContent? publish = null;
        lock (_gate)
        {
            _content = content;
            if (!_schedule.Pending)
            {
                publish = content.WithScreen(_screen);
            }
        }

        if (publish is not null)
        {
            _state.Update(publish);
        }
    }

    public void Dispose()
    {
        _stopping = true;
        _wake.Set();
        if (_thread.IsAlive)
        {
            _thread.Join(TimeSpan.FromSeconds(5));
        }

        if (!_thread.IsAlive)
        {
            _wake.Dispose();
        }
    }

    private TimeSpan Now() => _time.GetElapsedTime(_origin);

    private void Run()
    {
        while (!_stopping)
        {
            HostContent? publish = null;
            ScreenTarget? target = null;
            var capture = false;
            var generation = 0L;
            TimeSpan? wait;
            lock (_gate)
            {
                var now = Now();
                switch (_schedule.Next(now))
                {
                    case CaptureStep.Capture:
                        capture = true;
                        target = _target;
                        generation = _schedule.Generation;
                        break;
                    case CaptureStep.PublishWithoutScreen:
                        _screen = null;
                        publish = _content.WithScreen(null);
                        break;
                    default:
                        break;
                }

                wait = _schedule.NextDue - now;
            }

            if (publish is not null)
            {
                _state.Update(publish);
            }
            else if (capture)
            {
                Capture(target, generation);
            }
            else
            {
                _wake.WaitOne(wait is { } remaining ? (int)Math.Clamp(Math.Ceiling(remaining.TotalMilliseconds), 0, int.MaxValue) : Timeout.Infinite);
            }
        }
    }

    private void Capture(ScreenTarget? target, long generation)
    {
        using var frame = target is null ? null : Grab(target);
        FrameDecision decision;
        lock (_gate)
        {
            if (frame is null || frame.Blank)
            {
                _schedule.Failed(generation, Now());
                return;
            }

            decision = _schedule.Frame(generation, Now(), frame.Fingerprint);
        }

        if (decision is not (FrameDecision.PublishFirst or FrameDecision.PublishFinal))
        {
            return;
        }

        var encoded = Encode(frame);
        var stored = encoded is null ? null : _captures.Add(encoded, _grabber.ContentType);
        HostContent publish;
        lock (_gate)
        {
            if (generation != _schedule.Generation || (stored is null && decision == FrameDecision.PublishFinal))
            {
                return;
            }

            _screen = stored?.Path;
            publish = _content.WithScreen(_screen);
        }

        _state.Update(publish);
    }

    private IScreenFrame? Grab(ScreenTarget target)
    {
        try
        {
            return _grabber.Grab(target);
        }
        catch (Exception)
        {
            return null;
        }
    }

    private static byte[]? Encode(IScreenFrame frame)
    {
        try
        {
            return frame.Encode();
        }
        catch (Exception)
        {
            return null;
        }
    }
}
