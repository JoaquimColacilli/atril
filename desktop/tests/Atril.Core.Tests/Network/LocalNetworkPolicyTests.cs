using System.Net;
using Atril.Core.Network;

namespace Atril.Core.Tests.Network;

public sealed class LocalNetworkPolicyTests
{
    [Theory]
    [InlineData("127.0.0.1")]
    [InlineData("::1")]
    [InlineData("10.1.2.3")]
    [InlineData("172.16.0.1")]
    [InlineData("172.31.255.255")]
    [InlineData("192.168.0.23")]
    [InlineData("169.254.10.10")]
    [InlineData("fc00::1")]
    [InlineData("fd12:3456::1")]
    [InlineData("fe80::1")]
    [InlineData("::ffff:192.168.1.5")]
    public void AllowsLoopbackPrivateAndLinkLocal(string address)
    {
        LocalNetworkPolicy.IsAllowed(IPAddress.Parse(address)).ShouldBeTrue();
    }

    [Theory]
    [InlineData("8.8.8.8")]
    [InlineData("172.32.0.1")]
    [InlineData("172.15.255.255")]
    [InlineData("100.64.0.1")]
    [InlineData("2001:4860:4860::8888")]
    [InlineData("::ffff:8.8.8.8")]
    public void RejectsPublicAddresses(string address)
    {
        LocalNetworkPolicy.IsAllowed(IPAddress.Parse(address)).ShouldBeFalse();
    }
}
