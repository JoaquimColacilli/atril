using System.Globalization;
using System.Net;
using System.Net.Sockets;

namespace Atril.Core.Pairing;

public static class WebPairingLink
{
    public static string Build(IPAddress address, int port, string code, string mdnsHost)
    {
        ArgumentNullException.ThrowIfNull(address);
        ArgumentNullException.ThrowIfNull(code);
        ArgumentNullException.ThrowIfNull(mdnsHost);
        var host = address.AddressFamily == AddressFamily.InterNetworkV6 ? $"[{address}]" : address.ToString();
        return string.Create(
            CultureInfo.InvariantCulture,
            $"http://{host}:{port}/?code={Uri.EscapeDataString(code)}&name={Uri.EscapeDataString(mdnsHost)}");
    }

    public static string MdnsHost(string machineName)
    {
        ArgumentNullException.ThrowIfNull(machineName);
        return machineName.Trim().ToLowerInvariant() + ".local";
    }
}
