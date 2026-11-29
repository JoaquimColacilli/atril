using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace Atril.Core.Network;

public static class LocalAddresses
{
    private static readonly string[] VirtualAdapterMarkers =
        ["Hyper-V", "vEthernet", "VirtualBox", "VMware", "WSL", "Virtual", "Bluetooth", "TAP-", "Tailscale", "ZeroTier"];

    public static IReadOnlyList<IPAddress> PrivateIPv4()
    {
        var candidates = new List<(IPAddress Address, bool HasGateway)>();
        foreach (var adapter in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (adapter.OperationalStatus != OperationalStatus.Up
                || adapter.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel
                || IsVirtual(adapter))
            {
                continue;
            }

            var properties = adapter.GetIPProperties();
            var hasGateway = properties.GatewayAddresses.Any(gateway => gateway.Address.AddressFamily == AddressFamily.InterNetwork && !gateway.Address.Equals(IPAddress.Any));
            foreach (var unicast in properties.UnicastAddresses)
            {
                var address = unicast.Address;
                if (address.AddressFamily == AddressFamily.InterNetwork
                    && !IPAddress.IsLoopback(address)
                    && !IsLinkLocal(address)
                    && LocalNetworkPolicy.IsAllowed(address))
                {
                    candidates.Add((address, hasGateway));
                }
            }
        }

        return candidates
            .OrderByDescending(candidate => candidate.HasGateway)
            .Select(candidate => candidate.Address)
            .Distinct()
            .ToArray();
    }

    private static bool IsVirtual(NetworkInterface adapter) =>
        VirtualAdapterMarkers.Any(marker =>
            adapter.Name.Contains(marker, StringComparison.OrdinalIgnoreCase)
            || adapter.Description.Contains(marker, StringComparison.OrdinalIgnoreCase));

    private static bool IsLinkLocal(IPAddress address)
    {
        Span<byte> bytes = stackalloc byte[4];
        address.TryWriteBytes(bytes, out _);
        return bytes[0] == 169 && bytes[1] == 254;
    }
}
