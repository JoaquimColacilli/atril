using System.Diagnostics.CodeAnalysis;
using System.Globalization;
using System.Net;
using System.Text;
using System.Text.RegularExpressions;

namespace Atril.Core.Pairing;

public sealed partial record QrPayload(string HostId, string Name, string Code, int Port, IReadOnlyList<IPAddress> Addresses)
{
    private const string Prefix = "atril://pair?";

    public string ToUri()
    {
        var builder = new StringBuilder(Prefix)
            .Append("v=1")
            .Append("&id=").Append(Uri.EscapeDataString(HostId))
            .Append("&name=").Append(Uri.EscapeDataString(Name))
            .Append("&code=").Append(Uri.EscapeDataString(Code))
            .Append("&port=").Append(Port.ToString(CultureInfo.InvariantCulture));

        foreach (var address in Addresses)
        {
            builder.Append("&ip=").Append(address);
        }

        return builder.ToString();
    }

    public static bool TryParse(string uri, [NotNullWhen(true)] out QrPayload? payload)
    {
        payload = null;
        if (uri is null || !uri.StartsWith(Prefix, StringComparison.Ordinal))
        {
            return false;
        }

        var values = new Dictionary<string, string>(StringComparer.Ordinal);
        var addresses = new List<IPAddress>();
        foreach (var pair in uri[Prefix.Length..].Split('&', StringSplitOptions.RemoveEmptyEntries))
        {
            var separator = pair.IndexOf('=', StringComparison.Ordinal);
            if (separator <= 0)
            {
                return false;
            }

            var key = pair[..separator];
            var value = Uri.UnescapeDataString(pair[(separator + 1)..]);
            if (key == "ip")
            {
                if (!IPAddress.TryParse(value, out var address))
                {
                    return false;
                }

                addresses.Add(address);
            }
            else
            {
                values[key] = value;
            }
        }

        if (!values.TryGetValue("v", out var version) || version != "1"
            || !values.TryGetValue("id", out var hostId) || !HostIdFormat().IsMatch(hostId)
            || !values.TryGetValue("name", out var name) || string.IsNullOrWhiteSpace(name)
            || !values.TryGetValue("code", out var code) || !CodeFormat().IsMatch(code)
            || !values.TryGetValue("port", out var portText)
            || !int.TryParse(portText, NumberStyles.None, CultureInfo.InvariantCulture, out var port) || port is < 1 or > 65535
            || addresses.Count == 0)
        {
            return false;
        }

        payload = new QrPayload(hostId, name, code, port, addresses);
        return true;
    }

    [GeneratedRegex("^h_[a-f0-9]{16}$")]
    private static partial Regex HostIdFormat();

    [GeneratedRegex("^[0-9]{6}$")]
    private static partial Regex CodeFormat();
}
