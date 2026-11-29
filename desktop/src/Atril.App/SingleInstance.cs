namespace Atril.App;

internal static class SingleInstance
{
    public const string MutexName = @"Local\Atril.Host";

    public static bool IsRunning()
    {
        if (!Mutex.TryOpenExisting(MutexName, out var mutex))
        {
            return false;
        }

        mutex.Dispose();
        return true;
    }
}
