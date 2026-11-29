using System.Diagnostics;
using Atril.App.Platform;
using Atril.Core.Network;
using Atril.Core.Storage;

namespace Atril.App;

internal static class FirstRun
{
    public static bool Run(HostSettings settings)
    {
        ArgumentNullException.ThrowIfNull(settings);
        if (settings.FirstRunDone)
        {
            return false;
        }

        if (!Firewall.RuleExists())
        {
            MessageBox.Show(Text.FirstRunFirewall, Text.AppName, MessageBoxButtons.OK, MessageBoxIcon.Information);
            Firewall.CreateRule(settings.Port);
        }

        var addresses = LocalAddresses.PrivateIPv4();
        if (addresses.Count > 0 && NetworkCategory.For(addresses[0])?.IsPublic == true
            && MessageBox.Show(Text.FirstRunPublicNetwork, Text.AppName, MessageBoxButtons.OKCancel, MessageBoxIcon.Warning) == DialogResult.OK)
        {
            OpenNetworkSettings();
        }

        if (settings.AutoStart)
        {
            AutoStart.Enable();
        }

        HostSettingsStore.Save(AppPaths.Settings, settings with { FirstRunDone = true });
        return true;
    }

    public static void OpenNetworkSettings()
    {
        using var process = Process.Start(new ProcessStartInfo("ms-settings:network-status") { UseShellExecute = true });
    }

    public static void Uninstall()
    {
        AutoStart.Disable();
        if (Directory.Exists(AppPaths.Data))
        {
            Directory.Delete(AppPaths.Data, recursive: true);
        }
    }
}
