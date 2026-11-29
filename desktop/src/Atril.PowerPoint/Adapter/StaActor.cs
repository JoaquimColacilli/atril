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
    private volatile bool _stopping;

    public StaActor(string name, Func<TimeSpan> tick, Action shutdown, ILogger logger)
    {
        _tick = tick;
        _shutdown = shutdown;
        _logger = logger;
        _thread = new Thread(Run)
        {
            IsBackground = true,
            Name = name,
            Priority = ThreadPriority.BelowNormal,
        };
        _thread.SetApartmentState(ApartmentState.STA);
    }

    public void Start() => _thread.Start();

    public void Post(Action command)
    {
        _commands.Enqueue(command);
        _wake.Set();
    }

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
        var clock = Stopwatch.StartNew();
        var nextTick = TimeSpan.Zero;
        try
        {
            while (!_stopping)
            {
                var remaining = nextTick - clock.Elapsed;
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

                if (!_stopping && clock.Elapsed >= nextTick)
                {
                    var delay = FailureDelay;
                    Guard(() => delay = _tick());
                    nextTick = clock.Elapsed + delay;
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
