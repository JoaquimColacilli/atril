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
    private GCHandle _completion;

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

                var address = addresses[0];

                uint ip4 = BitConverter.ToUInt32(address.GetAddressBytes(), 0);
                var service = $"{name.Replace('.', '-')}.{ServiceType}";
                var host = $"{Dns.GetHostName()}.local";
                _instance = PInvoke.DnsServiceConstructInstance(service, host, ip4, null, (ushort)port, 0, 0, ["v", "id"], ["1", hostId]);
                if (_instance == null)
                {
                    Available = false;
                    return false;
                }

                var completion = new ManualResetEventSlim();
                _completion = GCHandle.Alloc(completion);
                _request = (DNS_SERVICE_REGISTER_REQUEST*)NativeMemory.AllocZeroed((nuint)sizeof(DNS_SERVICE_REGISTER_REQUEST));
                _request->Version = (uint)DNS_QUERY_OPTIONS.DNS_QUERY_REQUEST_VERSION1;
                _request->pServiceInstance = _instance;
                _request->pRegisterCompletionCallback = &OnCompleted;
                _request->pQueryContext = (void*)GCHandle.ToIntPtr(_completion);
                var status = PInvoke.DnsServiceRegister(_request, null);
                Available = status == PInvoke.DNS_REQUEST_PENDING;
                if (!Available)
                {
                    Release();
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
            completion.Set();
        }
    }

    [SupportedOSPlatformGuard("windows10.0.18362")]
    private static bool Supported() => OperatingSystem.IsWindowsVersionAtLeast(10, 0, MinimumBuild);

    private void Release()
    {
        if (!Supported())
        {
            return;
        }

        if (_request != null)
        {
            var completion = _completion.IsAllocated ? _completion.Target as ManualResetEventSlim : null;
            completion?.Reset();
            if (PInvoke.DnsServiceDeRegister(_request, null) == PInvoke.DNS_REQUEST_PENDING)
            {
                completion?.Wait(CompletionTimeout);
            }

            NativeMemory.Free(_request);
            _request = null;
        }

        if (_instance != null)
        {
            PInvoke.DnsServiceFreeInstance(_instance);
            _instance = null;
        }

        if (_completion.IsAllocated)
        {
            (_completion.Target as IDisposable)?.Dispose();
            _completion.Free();
        }
    }
}
