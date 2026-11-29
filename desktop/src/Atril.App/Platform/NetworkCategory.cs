using System.ComponentModel;
using System.Diagnostics;
using System.Globalization;
using System.Net;
using System.Net.NetworkInformation;
using System.Text;

namespace Atril.App.Platform;

internal sealed record NetworkProfile(string Name, bool IsPublic);

internal static class NetworkCategory
{
    private const int PublicCategory = 0;
    private const string Script =
        "-NoProfile -NonInteractive -Command \"[Console]::OutputEncoding=[Text.Encoding]::UTF8; " +
        "Get-NetConnectionProfile | ForEach-Object { '{0}|{1}|{2}' -f $_.InterfaceIndex, [int]$_.NetworkCategory, $_.Name }\"";

    public static NetworkProfile? For(IPAddress address)
    {
        var adapter = NetworkInterface
            .GetAllNetworkInterfaces()
            .FirstOrDefault(nic => nic.GetIPProperties().UnicastAddresses.Any(unicast => unicast.Address.Equals(address)));
        if (adapter is null)
        {
            return null;
        }

        var index = adapter.GetIPProperties().GetIPv4Properties()?.Index;
        return index is { } interfaceIndex && Profiles().TryGetValue(interfaceIndex, out var profile)
            ? profile
            : new NetworkProfile(adapter.Name, IsPublic: false);
    }

    private static Dictionary<int, NetworkProfile> Profiles()
    {
        var profiles = new Dictionary<int, NetworkProfile>();
        var powerShell = Path.Combine(Environment.SystemDirectory, "WindowsPowerShell", "v1.0", "powershell.exe");
        var info = new ProcessStartInfo(powerShell, Script)
        {
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            StandardOutputEncoding = Encoding.UTF8,
        };
        try
        {
            using var process = Process.Start(info);
            if (process is null)
            {
                return profiles;
            }

            var output = process.StandardOutput.ReadToEnd();
            process.WaitForExit();
            foreach (var line in output.Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            {
                var parts = line.Split('|', 3);
                if (parts.Length == 3
                    && int.TryParse(parts[0], NumberStyles.Integer, CultureInfo.InvariantCulture, out var index)
                    && int.TryParse(parts[1], NumberStyles.Integer, CultureInfo.InvariantCulture, out var category))
                {
                    profiles[index] = new NetworkProfile(parts[2], category == PublicCategory);
                }
            }
        }
        catch (Win32Exception)
        {
            return profiles;
        }

        return profiles;
    }
}
