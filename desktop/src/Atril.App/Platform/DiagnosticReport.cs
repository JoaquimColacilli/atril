using System.Diagnostics;
using System.Globalization;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using Atril.Core.Network;
using Atril.Core.Protocol;
using Atril.Core.Storage;
using Atril.PowerPoint;
using Atril.PowerPoint.Adapter;

namespace Atril.App.Platform;

internal static class DiagnosticReport
{
    private static readonly TimeSpan HealthTimeout = TimeSpan.FromSeconds(2);

    public static async Task<string> BuildAsync(HostSettings settings, StateSnapshot? snapshot, PowerPointDiagnostics? powerPoint, bool listening, bool? discovery)
    {
        ArgumentNullException.ThrowIfNull(settings);
        var text = new StringBuilder();
        var culture = CultureInfo.InvariantCulture;
        text.AppendLine(culture, $"Atril {HostVersion.Of(typeof(DiagnosticReport).Assembly)} diagnose at {DateTimeOffset.Now:yyyy-MM-dd HH:mm:ss zzz}");
        text.AppendLine(culture, $"Windows {Environment.OSVersion.Version} ({RuntimeInformation.OSArchitecture}), {(Environment.Is64BitOperatingSystem ? 64 : 32)}-bit OS, {(Environment.Is64BitProcess ? 64 : 32)}-bit process");
        text.AppendLine(culture, $"{RuntimeInformation.FrameworkDescription}");
        text.AppendLine(culture, $"Host {settings.HostId} '{settings.Name}' port {settings.Port}");
        text.AppendLine();

        text.AppendLine(culture, $"PowerPoint registered: {PowerPointPresentationSource.IsInstalled}");
        text.AppendLine(culture, $"POWERPNT.EXE running: {IsPowerPointRunning()}");
        if (powerPoint is not null)
        {
            text.AppendLine(culture, $"PowerPoint version: {powerPoint.Version ?? "unknown"}");
            text.AppendLine(culture, $"Running but not attachable: {powerPoint.RunningButNotAttachable}");
            text.AppendLine(culture, $"Last export: {(powerPoint.LastExportDuration is { } duration ? $"{duration.TotalMilliseconds:0} ms" : "none")}");
            text.AppendLine(culture, $"Missing images during show: {powerPoint.MissingImagesDuringShow}");
        }

        if (snapshot is not null)
        {
            text.AppendLine(culture, $"State revision {snapshot.Revision}: powerPoint={snapshot.PowerPoint}, presentation={snapshot.Presentation?.Title ?? "none"} ({snapshot.Presentation?.ImagesReady ?? 0}/{snapshot.Presentation?.SlideCount ?? 0} images), show={snapshot.Show?.Status.ToString() ?? "none"}");
        }

        text.AppendLine();
        foreach (var adapter in NetworkInterface.GetAllNetworkInterfaces().Where(nic => nic.OperationalStatus == OperationalStatus.Up && nic.GetIPProperties().UnicastAddresses.Any(unicast => unicast.Address.AddressFamily == AddressFamily.InterNetwork)))
        {
            var properties = adapter.GetIPProperties();
            var addresses = string.Join(", ", properties.UnicastAddresses.Where(unicast => unicast.Address.AddressFamily == AddressFamily.InterNetwork).Select(unicast => unicast.Address));
            var gateways = string.Join(", ", properties.GatewayAddresses.Select(gateway => gateway.Address));
            text.AppendLine(culture, $"Adapter '{adapter.Name}' ({adapter.NetworkInterfaceType}): {addresses}; gateway {gateways}");
        }

        var privateAddresses = LocalAddresses.PrivateIPv4();
        text.AppendLine(culture, $"Advertised addresses: {string.Join(", ", privateAddresses)}");
        if (privateAddresses.Count > 0)
        {
            var profile = NetworkCategory.For(privateAddresses[0]);
            text.AppendLine(culture, $"Network for {privateAddresses[0]}: {profile?.Name ?? "unknown"}, public={profile?.IsPublic.ToString() ?? "unknown"}");
        }

        text.AppendLine(culture, $"Firewall rule '{Firewall.RuleName}': {(Firewall.RuleExists() ? "present" : "missing")}");
        text.AppendLine(culture, $"Port {settings.Port}: {(listening ? "Atril is listening" : PortState(settings.Port))}");
        text.AppendLine(culture, $"Autostart: {AutoStart.IsEnabled()}");
        text.AppendLine(culture, $"DNS-SD _atril._tcp: {discovery switch { true => "registered", false => "unavailable", null => "not checked from --diagnose" }}");
        text.AppendLine();

        using var http = new HttpClient { Timeout = HealthTimeout };
        foreach (var address in privateAddresses.Prepend(IPAddress.Loopback))
        {
            text.AppendLine(culture, $"GET http://{address}:{settings.Port}/v1/health -> {await Health(http, address, settings.Port).ConfigureAwait(false)}");
        }

        return text.ToString();
    }

    private static async Task<string> Health(HttpClient http, IPAddress address, int port)
    {
        var watch = Stopwatch.StartNew();
        try
        {
            using var response = await http.GetAsync(new Uri($"http://{address}:{port.ToString(CultureInfo.InvariantCulture)}/v1/health")).ConfigureAwait(false);
            return string.Create(CultureInfo.InvariantCulture, $"{(int)response.StatusCode} in {watch.ElapsedMilliseconds} ms");
        }
        catch (HttpRequestException exception)
        {
            return $"failed: {exception.Message}";
        }
        catch (TaskCanceledException)
        {
            return "timed out";
        }
    }

    private static string PortState(int port) =>
        IPGlobalProperties.GetIPGlobalProperties().GetActiveTcpListeners().Any(endpoint => endpoint.Port == port) ? "in use by another program" : "free";

    private static bool IsPowerPointRunning()
    {
        var processes = Process.GetProcessesByName("POWERPNT");
        foreach (var process in processes)
        {
            process.Dispose();
        }

        return processes.Length > 0;
    }
}
