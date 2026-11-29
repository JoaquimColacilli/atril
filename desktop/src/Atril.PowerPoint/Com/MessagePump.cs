using System.Diagnostics;
using Windows.Win32;
using Windows.Win32.Foundation;
using Windows.Win32.UI.WindowsAndMessaging;

namespace Atril.PowerPoint.Com;

internal static class MessagePump
{
    public static void Drain()
    {
        while (PInvoke.PeekMessage(out var message, HWND.Null, 0, 0, PEEK_MESSAGE_REMOVE_TYPE.PM_REMOVE))
        {
            PInvoke.TranslateMessage(in message);
            PInvoke.DispatchMessage(in message);
        }
    }

    public static void Wait(WaitHandle? wake, TimeSpan timeout)
    {
        var milliseconds = (uint)Math.Clamp(timeout.TotalMilliseconds, 0, int.MaxValue);
        if (wake is null)
        {
            PInvoke.MsgWaitForMultipleObjectsEx([], milliseconds, QUEUE_STATUS_FLAGS.QS_ALLINPUT, MSG_WAIT_FOR_MULTIPLE_OBJECTS_EX_FLAGS.MWMO_INPUTAVAILABLE);
        }
        else
        {
            var handle = new HANDLE(wake.SafeWaitHandle.DangerousGetHandle());
            PInvoke.MsgWaitForMultipleObjectsEx([handle], milliseconds, QUEUE_STATUS_FLAGS.QS_ALLINPUT, MSG_WAIT_FOR_MULTIPLE_OBJECTS_EX_FLAGS.MWMO_INPUTAVAILABLE);
        }

        Drain();
    }

    public static void PumpFor(TimeSpan duration)
    {
        var start = Stopwatch.GetTimestamp();
        while (true)
        {
            var remaining = duration - Stopwatch.GetElapsedTime(start);
            if (remaining <= TimeSpan.Zero)
            {
                Drain();
                return;
            }

            Wait(null, remaining);
        }
    }
}
