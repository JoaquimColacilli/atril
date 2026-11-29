using Windows.Win32;

namespace Atril.PowerPoint.Com;

internal static class ActiveObject
{
    public const string PowerPointProgId = "PowerPoint.Application";

    public static bool IsRegistered(string progId) => PInvoke.CLSIDFromProgIDEx(progId, out _).Succeeded;

    public static unsafe object? Find(string progId)
    {
        if (PInvoke.CLSIDFromProgIDEx(progId, out var clsid).Failed)
        {
            return null;
        }

        return PInvoke.GetActiveObject(in clsid, null, out var instance).Succeeded ? instance : null;
    }
}
