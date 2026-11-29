using System.Net;
using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;
using System.Runtime.Versioning;
using Atril.Core.Network;
using Windows.Win32;
using Windows.Win32.NetworkManagement.Dns;

namespace Atril.App.Platform;

internal sealed unsafe class DnsSdAdvertiser : IDisposable
{
    private const string ServiceType = "_atril._tcp.local";
    private const int MinimumBuild = 18362;
    private static readonly TimeSpan CompletionTimeout = TimeSpan.FromSeconds(2);

    private readonly Lock _gate = new();
    private DNS_SERVICE_INSTANCE* _instance;
    private DNS_SERVICE_REGISTER_REQUEST* _request;
    private GCHandle _registered;

    public bool Available { get; private set; } = true;

    public bool Register(string name, string hostId, int port)
    {
        lock (_gate)
        {
            Release();
            if (!Supported())
            {
                Available = false;
                return false;
            }

            try
            {
                var addresses = LocalAddresses.PrivateIPv4();
                if (addresses.Count == 0)
                {
                    return false;
                }

                uint ip4 = BitConverter.ToUInt32(addresses[0].GetAddressBytes(), 0);
                var service = $"{name.Replace('.', '-')}.{ServiceType}";
                var host = $"{Dns.GetHostName()}.local";
                _instance = PInvoke.DnsServiceConstructInstance(service, host, ip4, null, (ushort)port, 0, 0, ["v", "id"], ["1", hostId]);
                if (_instance == null)
                {
                    Available = false;
                    return false;
                }

                _registered = GCHandle.Alloc(new ManualResetEventSlim());
                _request = (DNS_SERVICE_REGISTER_REQUEST*)NativeMemory.AllocZeroed((nuint)sizeof(DNS_SERVICE_REGISTER_REQUEST));
                _request->Version = (uint)DNS_QUERY_OPTIONS.DNS_QUERY_REQUEST_VERSION1;
                _request->pServiceInstance = _instance;
                _request->pRegisterCompletionCallback = &OnCompleted;
                _request->pQueryContext = (void*)GCHandle.ToIntPtr(_registered);
                Available = PInvoke.DnsServiceRegister(_request, null) == PInvoke.DNS_REQUEST_PENDING;
                if (!Available)
                {
                    Free(null);
                }

                return Available;
            }
            catch (EntryPointNotFoundException)
            {
                Available = false;
                return false;
            }
            catch (DllNotFoundException)
            {
                Available = false;
                return false;
            }
        }
    }

    public void Dispose()
    {
        lock (_gate)
        {
            Release();
        }
    }

    [UnmanagedCallersOnly(CallConvs = [typeof(CallConvStdcall)])]
    private static void OnCompleted(uint status, void* context, DNS_SERVICE_INSTANCE* instance)
    {
        if (instance != null && Supported())
        {
            PInvoke.DnsServiceFreeInstance(instance);
        }

        if (context != null && GCHandle.FromIntPtr((nint)context).Target is ManualResetEventSlim completion)
        {
            try
            {
                completion.Set();
            }
            catch (ObjectDisposedException)
            {
            }
        }
    }

    [SupportedOSPlatformGuard("windows10.0.18362")]
    private static bool Supported() => OperatingSystem.IsWindowsVersionAtLeast(10, 0, MinimumBuild);

    private static bool Wait(GCHandle handle) =>
        handle.IsAllocated && handle.Target is ManualResetEventSlim completion && completion.Wait(CompletionTimeout);

    private void Release()
    {
        if (!Supported() || _request == null)
        {
            return;
        }

        if (!Wait(_registered))
        {
            Abandon();
            return;
        }

        var deregistered = GCHandle.Alloc(new ManualResetEventSlim());
        _request->pQueryContext = (void*)GCHandle.ToIntPtr(deregistered);
        if (PInvoke.DnsServiceDeRegister(_request, null) == PInvoke.DNS_REQUEST_PENDING && !Wait(deregistered))
        {
            Abandon();
            return;
        }

        Free(deregistered);
    }

    private void Free(GCHandle? extra)
    {
        if (_request != null)
        {
            NativeMemory.Free(_request);
        }

        if (_instance != null && Supported())
        {
            PInvoke.DnsServiceFreeInstance(_instance);
        }

        if (extra is { IsAllocated: true } other)
        {
            (other.Target as IDisposable)?.Dispose();
            other.Free();
        }

        if (_registered.IsAllocated)
        {
            (_registered.Target as IDisposable)?.Dispose();
            _registered.Free();
        }

        Abandon();
    }

    private void Abandon()
    {
        _request = null;
        _instance = null;
        _registered = default;
    }
}
