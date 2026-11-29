namespace Atril.Core.Live;

public sealed record CaptureTimings(TimeSpan First, TimeSpan Fallback, TimeSpan Interval, TimeSpan Limit)
{
    public static CaptureTimings Default { get; } = new(
        TimeSpan.FromMilliseconds(150),
        TimeSpan.FromMilliseconds(300),
        TimeSpan.FromMilliseconds(120),
        TimeSpan.FromSeconds(4));
}

public enum CaptureStep
{
    Wait,
    Capture,
    PublishWithoutScreen,
}

public enum FrameDecision
{
    Stale,
    PublishFirst,
    Continue,
    PublishFinal,
    Settled,
}

public sealed class CaptureSchedule(CaptureTimings timings)
{
    private long _generation;
    private bool _capturing;
    private bool _pending;
    private TimeSpan _startedAt;
    private TimeSpan _fallbackAt;
    private TimeSpan _captureAt;
    private ulong? _previous;
    private ulong? _published;

    public long Generation => _generation;

    public bool Pending => _pending;

    public TimeSpan? NextDue => (_capturing, _pending) switch
    {
        (true, true) => _captureAt < _fallbackAt ? _captureAt : _fallbackAt,
        (true, false) => _captureAt,
        (false, true) => _fallbackAt,
        _ => null,
    };

    public void Trigger(TimeSpan now)
    {
        _generation++;
        if (!_pending)
        {
            _pending = true;
            _fallbackAt = now + timings.Fallback;
        }

        _capturing = true;
        _startedAt = now;
        _captureAt = now + timings.First;
        _previous = null;
        _published = null;
    }

    public void Stop()
    {
        _generation++;
        _capturing = false;
        _pending = false;
        _previous = null;
        _published = null;
    }

    public CaptureStep Next(TimeSpan now)
    {
        if (_capturing && now >= _captureAt)
        {
            return CaptureStep.Capture;
        }

        if (_pending && now >= _fallbackAt)
        {
            _pending = false;
            return CaptureStep.PublishWithoutScreen;
        }

        return CaptureStep.Wait;
    }

    public FrameDecision Frame(long generation, TimeSpan now, ulong fingerprint)
    {
        if (generation != _generation || !_capturing)
        {
            return FrameDecision.Stale;
        }

        var previous = _previous;
        _previous = fingerprint;
        _captureAt = now + timings.Interval;
        var expired = now - _startedAt >= timings.Limit;
        if (_published is null)
        {
            _pending = false;
            _published = fingerprint;
            _capturing = !expired;
            return FrameDecision.PublishFirst;
        }

        if (previous != fingerprint && !expired)
        {
            return FrameDecision.Continue;
        }

        _capturing = false;
        if (fingerprint == _published)
        {
            return FrameDecision.Settled;
        }

        _published = fingerprint;
        return FrameDecision.PublishFinal;
    }

    public void Failed(long generation, TimeSpan now)
    {
        if (generation != _generation || !_capturing)
        {
            return;
        }

        _captureAt = now + timings.Interval;
        if (now - _startedAt >= timings.Limit)
        {
            _capturing = false;
        }
    }
}
