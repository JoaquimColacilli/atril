namespace Atril.App.Platform;

internal sealed class InstanceSignal : IDisposable
{
    private const string Name = @"Local\Atril.Host.Show";
    private readonly EventWaitHandle _event = new(initialState: false, EventResetMode.AutoReset, Name);
    private readonly RegisteredWaitHandle _registration;

    public InstanceSignal(Action onSignal)
    {
        _registration = ThreadPool.RegisterWaitForSingleObject(_event, (_, _) => onSignal(), null, Timeout.Infinite, executeOnlyOnce: false);
    }

    public static void NotifyRunningInstance()
    {
        if (EventWaitHandle.TryOpenExisting(Name, out var running))
        {
            running.Set();
            running.Dispose();
        }
    }

    public void Dispose()
    {
        _registration.Unregister(null);
        _event.Dispose();
    }
}
