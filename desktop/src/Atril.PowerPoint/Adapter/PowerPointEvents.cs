using System.Runtime.InteropServices;
using Atril.PowerPoint.Com;
using Microsoft.Extensions.Logging;
using PowerPointInterop = Microsoft.Office.Interop.PowerPoint;

namespace Atril.PowerPoint.Adapter;

internal sealed class PowerPointEvents : IDisposable
{
    private static readonly TimeSpan Idle = TimeSpan.FromHours(1);

    private readonly StaActor _actor;
    private readonly Action _trigger;
    private readonly ILogger _logger;
    private PowerPointInterop.Application? _application;
    private int _received;

    public PowerPointEvents(Action trigger, ILogger logger)
    {
        _trigger = trigger;
        _logger = logger;
        _actor = new StaActor("Atril PowerPoint eventos", () => Idle, Unsubscribe, logger, ThreadPriority.Normal);
    }

    public int Received => Volatile.Read(ref _received);

    public void Start() => _actor.Start();

    public void Attach() => _actor.Post(Subscribe);

    public void Detach() => _actor.Post(Unsubscribe);

    public void Dispose() => _actor.Dispose();

    private void Subscribe()
    {
        if (_application is not null)
        {
            return;
        }

        object? instance;
        try
        {
            instance = ActiveObject.Find(ActiveObject.PowerPointProgId);
        }
        catch (COMException)
        {
            return;
        }

        if (instance is not PowerPointInterop.Application application)
        {
            ComScope.Release(instance);
            return;
        }

        try
        {
            application.SlideShowNextSlide += OnSlide;
            application.SlideShowNextClick += OnClick;
            application.SlideShowOnNext += OnSlide;
            application.SlideShowOnPrevious += OnSlide;
            _application = application;
            PowerPointLog.EventsSubscribed(_logger);
        }
        catch (COMException exception)
        {
            PowerPointLog.EventsUnavailable(_logger, exception.HResult);
            Unhook(application);
            ComScope.Release(application);
        }
        catch (InvalidCastException)
        {
            PowerPointLog.EventsUnavailable(_logger, 0);
            Unhook(application);
            ComScope.Release(application);
        }
    }

    private void Unsubscribe()
    {
        var application = _application;
        _application = null;
        if (application is null)
        {
            return;
        }

        Unhook(application);
        ComScope.Release(application);
    }

    private void Unhook(PowerPointInterop.Application application)
    {
        try
        {
            application.SlideShowNextSlide -= OnSlide;
            application.SlideShowNextClick -= OnClick;
            application.SlideShowOnNext -= OnSlide;
            application.SlideShowOnPrevious -= OnSlide;
        }
        catch (COMException)
        {
        }
        catch (InvalidComObjectException)
        {
        }
    }

    private void OnSlide(PowerPointInterop.SlideShowWindow window) => Signal(window);

    private void OnClick(PowerPointInterop.SlideShowWindow window, PowerPointInterop.Effect effect)
    {
        ComScope.Release(effect);
        Signal(window);
    }

    private void Signal(object window)
    {
        Interlocked.Increment(ref _received);
        ComScope.Release(window);
        _trigger();
    }
}
