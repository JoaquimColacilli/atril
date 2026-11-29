using Atril.Core.Live;
using Windows.Win32;
using Windows.Win32.Foundation;
using Windows.Win32.Graphics.Dwm;

namespace Atril.PowerPoint.Adapter;

internal static class ScreenTargets
{
    public static unsafe ScreenTarget? For(nint window)
    {
        RECT bounds;
        var result = PInvoke.DwmGetWindowAttribute((HWND)window, DWMWINDOWATTRIBUTE.DWMWA_EXTENDED_FRAME_BOUNDS, &bounds, (uint)sizeof(RECT));
        if (result.Failed || bounds.right <= bounds.left || bounds.bottom <= bounds.top)
        {
            return null;
        }

        return new ScreenTarget(window, bounds.left, bounds.top, bounds.right - bounds.left, bounds.bottom - bounds.top);
    }
}
