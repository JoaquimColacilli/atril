using System.Globalization;
using System.Resources;
using Atril.Core.Status;

namespace Atril.App;

internal static class Text
{
    private const int MaxTooltip = 127;
    private static readonly ResourceManager Resources = new("Atril.App.Strings", typeof(Text).Assembly);

    public static string AppName => Get(nameof(AppName));

    public static string TrayExit => Get(nameof(TrayExit));

    public static string TrayWaitingPowerPoint => Get(nameof(TrayWaitingPowerPoint));

    public static string TrayConnect => Get(nameof(TrayConnect));

    public static string TrayDevices => Get(nameof(TrayDevices));

    public static string TrayNoDevices => Get(nameof(TrayNoDevices));

    public static string TrayAutoStart => Get(nameof(TrayAutoStart));

    public static string TrayRegenerate => Get(nameof(TrayRegenerate));

    public static string TrayRepair => Get(nameof(TrayRepair));

    public static string TrayDiagnose => Get(nameof(TrayDiagnose));

    public static string TrayOpenLog => Get(nameof(TrayOpenLog));

    public static string RepairOk => Get(nameof(RepairOk));

    public static string ConnectWindowTitle => Get(nameof(ConnectWindowTitle));

    public static string ConnectTitle => Get(nameof(ConnectTitle));

    public static string ConnectBody => Get(nameof(ConnectBody));

    public static string ConnectExpired => Get(nameof(ConnectExpired));

    public static string ConnectRenew => Get(nameof(ConnectRenew));

    public static string ConnectNoNetwork => Get(nameof(ConnectNoNetwork));

    public static string ConnectPowerPointClosed => Get(nameof(ConnectPowerPointClosed));

    public static string ConnectPowerPointHidden => Get(nameof(ConnectPowerPointHidden));

    public static string ConnectProblemTitle => Get(nameof(ConnectProblemTitle));

    public static string ConnectFixPublic => Get(nameof(ConnectFixPublic));

    public static string ConnectFixFirewall => Get(nameof(ConnectFixFirewall));

    public static string ConnectDiscoveryUnavailable => Get(nameof(ConnectDiscoveryUnavailable));

    public static string FirstRunFirewall => Get(nameof(FirstRunFirewall));

    public static string FirstRunPublicNetwork => Get(nameof(FirstRunPublicNetwork));

    public static string SelfTestTitle => Get(nameof(SelfTestTitle));

    public static string SelfTestNotInstalled => Get(nameof(SelfTestNotInstalled));

    public static string SelfTestPresentationsOpen => Get(nameof(SelfTestPresentationsOpen));

    public static string SelfTestAtrilRunning => Get(nameof(SelfTestAtrilRunning));

    public static string SelfTestClosePowerPoint => Get(nameof(SelfTestClosePowerPoint));

    public static string SelfTestPassed(string path) => Format(nameof(SelfTestPassed), path);

    public static string SelfTestFailed(string path) => Format(nameof(SelfTestFailed), path);

    public static string TrayUnpairDevice(string name) => Format(nameof(TrayUnpairDevice), name);

    public static string ConnectExpires(TimeSpan remaining) =>
        Format(nameof(ConnectExpires), string.Create(CultureInfo.InvariantCulture, $"{(int)remaining.TotalMinutes}:{remaining.Seconds:00}"));

    public static string ConnectNetwork(string network, string address) => Format(nameof(ConnectNetwork), network, address);

    public static string ConnectPowerPoint(string title) => Format(nameof(ConnectPowerPoint), title);

    public static string ConnectImages(int ready, int total) => Format(nameof(ConnectImages), ready, total);

    public static string ConnectMissingImages(int missing) => Format(nameof(ConnectMissingImages), missing);

    public static string ConnectVersion(string version) => Format(nameof(ConnectVersion), version);

    public static string DiagnoseSaved(string path) => Format(nameof(DiagnoseSaved), path);

    public static string ConnectDevices(int count) =>
        count switch
        {
            0 => Get("ConnectDevicesNone"),
            1 => Get("ConnectDevicesOne"),
            _ => Format("ConnectDevicesMany", count),
        };

    public static string ConnectProblem(NetworkProblem problem, int port) =>
        problem switch
        {
            NetworkProblem.PublicNetwork => Get("ConnectProblemPublic"),
            NetworkProblem.FirewallMissing => Get("ConnectProblemFirewall"),
            NetworkProblem.PortInUse => Format("ConnectProblemPort", port),
            _ => Get("ConnectProblemNoNetwork"),
        };

    public static string Problem(NetworkProblem problem, int port) =>
        problem switch
        {
            NetworkProblem.PublicNetwork => Get("ProblemPublicNetwork"),
            NetworkProblem.FirewallMissing => Get("ProblemFirewallMissing"),
            NetworkProblem.PortInUse => Format("ProblemPortInUse", port),
            _ => Get("ProblemNoNetwork"),
        };

    public static string Tooltip(HostStatus status, int port)
    {
        ArgumentNullException.ThrowIfNull(status);
        var devices = status.Devices == 1 ? Get("DevicesOne") : Format("DevicesMany", status.Devices);
        var text = status.State switch
        {
            TrayState.Problem when status.Problem is { } problem => Format("TrayProblem", Problem(problem, port)),
            TrayState.WaitingPowerPoint when status.PowerPointHidden => Get("TrayPowerPointHidden"),
            TrayState.WaitingPowerPoint => Get("TrayWaitingPowerPoint"),
            TrayState.Preparing => Format("TrayPreparing", status.ImagesReady, status.SlideCount),
            TrayState.ShowRunning when status.MissingImages > 0 => Format("TrayMissingImages", status.MissingImages),
            TrayState.ShowRunning when status.Position is { } position => Format("TrayShow", position, status.Total ?? 0, devices),
            TrayState.ShowRunning => Format("TrayShowHidden", devices),
            _ => Format("TrayReady", devices),
        };
        return Fit(text);
    }

    public static string Get(string name) =>
        Resources.GetString(name, CultureInfo.CurrentUICulture) ?? throw new InvalidOperationException($"Missing string resource {name}.");

    public static string Format(string name, params object[] values) =>
        string.Format(CultureInfo.CurrentCulture, Get(name), values);

    private static string Fit(string text)
    {
        if (text.Length <= MaxTooltip)
        {
            return text;
        }

        var cut = text.LastIndexOf(' ', MaxTooltip - 2);
        return string.Concat(text.AsSpan(0, cut > 0 ? cut : MaxTooltip - 1), "…");
    }
}
