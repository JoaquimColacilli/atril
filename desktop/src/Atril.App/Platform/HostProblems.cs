using Atril.Core.Network;
using Atril.Core.Status;

namespace Atril.App.Platform;

internal sealed record HostCheck(NetworkProblem? Problem, NetworkProfile? Network);

internal static class HostProblems
{
    public static HostCheck Detect(bool listening)
    {
        var addresses = LocalAddresses.PrivateIPv4();
        if (addresses.Count == 0)
        {
            return new HostCheck(NetworkProblem.NoNetwork, null);
        }

        var network = NetworkCategory.For(addresses[0]);
        if (!listening)
        {
            return new HostCheck(NetworkProblem.PortInUse, network);
        }

        if (!Firewall.RuleExists())
        {
            return new HostCheck(NetworkProblem.FirewallMissing, network);
        }

        return new HostCheck(network?.IsPublic == true ? NetworkProblem.PublicNetwork : null, network);
    }
}
