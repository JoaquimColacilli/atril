using Atril.Core.Network;
using Atril.Core.Status;

namespace Atril.App.Platform;

internal static class HostProblems
{
    public static NetworkProblem? Detect(bool listening)
    {
        var addresses = LocalAddresses.PrivateIPv4();
        if (addresses.Count == 0)
        {
            return NetworkProblem.NoNetwork;
        }

        if (!listening)
        {
            return NetworkProblem.PortInUse;
        }

        if (!Firewall.RuleExists())
        {
            return NetworkProblem.FirewallMissing;
        }

        return NetworkCategory.For(addresses[0])?.IsPublic == true ? NetworkProblem.PublicNetwork : null;
    }
}
