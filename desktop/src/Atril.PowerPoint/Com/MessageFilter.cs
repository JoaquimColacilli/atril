using System.Runtime.InteropServices;
using Atril.PowerPoint.Adapter;
using Windows.Win32;
using Windows.Win32.Foundation;
using Windows.Win32.Media.Audio;
using Windows.Win32.System.Com;

namespace Atril.PowerPoint.Com;

[ComVisible(true)]
internal sealed class MessageFilter : IMessageFilter
{
    private const uint ServerCallIsHandled = 0;
    private const uint PendingMessageWaitDefaultProcess = 2;

    private MessageFilter()
    {
    }

    public static IDisposable Register()
    {
        PInvoke.CoRegisterMessageFilter(new MessageFilter(), out var previous).ThrowOnFailure();
        return new Registration(previous);
    }

    public unsafe uint HandleInComingCall(uint dwCallType, HTASK htaskCaller, uint dwTickCount, INTERFACEINFO_unmanaged* lpInterfaceInfo) =>
        ServerCallIsHandled;

    public uint RetryRejectedCall(HTASK htaskCallee, uint dwTickCount, uint dwRejectType) =>
        unchecked((uint)BusyRetryPolicy.Delay((int)Math.Min(dwTickCount, int.MaxValue)));

    public uint MessagePending(HTASK htaskCallee, uint dwTickCount, uint dwPendingType) =>
        PendingMessageWaitDefaultProcess;

    private sealed class Registration(IMessageFilter? previous) : IDisposable
    {
        public void Dispose() => PInvoke.CoRegisterMessageFilter(previous, out _);
    }
}
