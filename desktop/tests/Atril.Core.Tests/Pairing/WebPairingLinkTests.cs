using System.Net;
using Atril.Core.Pairing;

namespace Atril.Core.Tests.Pairing;

public sealed class WebPairingLinkTests
{
    [Fact]
    public void TheIpadLinkOpensTheHostWithTheCodeAndItsLocalName()
    {
        var link = WebPairingLink.Build(IPAddress.Parse("192.168.0.122"), 47900, "017844", WebPairingLink.MdnsHost("NOTEBOOK-IGLESIA"));

        link.ShouldBe("http://192.168.0.122:47900/?code=017844&name=notebook-iglesia.local");
    }

    [Fact]
    public void IPv6AddressesGoBetweenBrackets()
    {
        var link = WebPairingLink.Build(IPAddress.Parse("fe80::1"), 47900, "017844", "pc.local");

        link.ShouldStartWith("http://[fe80::1]:47900/");
    }
}
