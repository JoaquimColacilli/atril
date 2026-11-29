using System.Collections.Concurrent;
using System.Diagnostics;
using Atril.PowerPoint.Com;
using Microsoft.Extensions.Logging;

namespace Atril.PowerPoint.Adapter;

internal sealed class StaActor : IDisposable
{
    private static readonly TimeSpan FailureDelay = TimeSpan.FromSeconds(1);

    private readonly Thread _thread;
    private readonly AutoResetEvent _wake = new(false);
    private readonly ConcurrentQueue<Action> _commands = new();
    private readonly Func<TimeSpan> _tick;
    private readonly Action _shutdown;
    private readonly ILogger _logger;
    private readonly Stopwatch _clock = new();
    private TimeSpan _nextTick;
    private volatile bool _stopping;

    public StaActor(string name, Func<TimeSpan> tick, Action shutdown, ILogger logger, ThreadPriority priority = ThreadPriority.BelowNormal)
    {
        _tick = tick;
        _shutdown = shutdown;
        _logger = logger;
        _thread = new Thread(Run)
        {
            IsBackground = true,
            Name = name,
            Priority = priority,
        };
        _thread.SetApartmentState(ApartmentState.STA);
    }

    public void Start() => _thread.Start();

    public void Post(Action command)
    {
        _commands.Enqueue(command);
        _wake.Set();
    }

    public void Soon(TimeSpan delay) => Post(() =>
    {
        var due = _clock.Elapsed + delay;
        if (due < _nextTick)
        {
            _nextTick = due;
        }
    });

    public void Dispose()
    {
        _stopping = true;
        _wake.Set();
        if (_thread.IsAlive)
        {
            _thread.Join(TimeSpan.FromSeconds(15));
        }

        _wake.Dispose();
    }

    private void Run()
    {
        using var filter = MessageFilter.Register();
        _clock.Start();
        try
        {
            while (!_stopping)
            {
                var remaining = _nextTick - _clock.Elapsed;
                if (remaining > TimeSpan.Zero)
                {
                    MessagePump.Wait(_wake, remaining);
                }
                else
                {
                    MessagePump.Drain();
                }

                while (!_stopping && _commands.TryDequeue(out var command))
                {
                    Guard(command);
                }

                if (!_stopping && _clock.Elapsed >= _nextTick)
                {
                    var delay = FailureDelay;
                    Guard(() => delay = _tick());
                    _nextTick = _clock.Elapsed + delay;
                }
            }
        }
        finally
        {
            Guard(_shutdown);
        }
    }

    private void Guard(Action action)
    {
        try
        {
            action();
        }
        catch (Exception exception)
        {
            PowerPointLog.ActorStepFailed(_logger, exception);
        }
    }
}
