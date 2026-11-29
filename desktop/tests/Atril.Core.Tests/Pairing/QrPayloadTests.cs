using System.Net;
using Atril.Core.Pairing;

namespace Atril.Core.Tests.Pairing;

public sealed class QrPayloadTests
{
    private static readonly QrPayload Documented = new(
        "h_3c9e1f0a7b2d4e68",
        "Notebook Iglesia",
        "482913",
        47900,
        [IPAddress.Parse("192.168.0.23"), IPAddress.Parse("10.0.0.5")]);

    [Fact]
    public void BuildsTheDocumentedUri()
    {
        Documented.ToUri().ShouldBe("atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=Notebook%20Iglesia&code=482913&port=47900&ip=192.168.0.23&ip=10.0.0.5");
    }

    [Fact]
    public void EscapesAccentsAndReservedCharacters()
    {
        var payload = Documented with { Name = "Iglesia Córdoba & Co" };

        payload.ToUri().ShouldContain("name=Iglesia%20C%C3%B3rdoba%20%26%20Co");
    }

    [Fact]
    public void ParsesWhatItBuilds()
    {
        var payload = Documented with { Name = "Iglesia Córdoba & Co" };

        QrPayload.TryParse(payload.ToUri(), out var parsed).ShouldBeTrue();

        parsed!.HostId.ShouldBe(payload.HostId);
        parsed.Name.ShouldBe(payload.Name);
        parsed.Code.ShouldBe(payload.Code);
        parsed.Port.ShouldBe(payload.Port);
        parsed.Addresses.ShouldBe(payload.Addresses);
    }

    [Theory]
    [InlineData("https://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900&ip=192.168.0.23")]
    [InlineData("atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&port=47900&ip=192.168.0.23")]
    [InlineData("atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=99999&ip=192.168.0.23")]
    [InlineData("atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900")]
    [InlineData("atril://pair?v=1&id=nope&name=N&code=482913&port=47900&ip=192.168.0.23")]
    [InlineData("atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=48291&port=47900&ip=192.168.0.23")]
    public void RejectsInvalidPayloads(string uri)
    {
        QrPayload.TryParse(uri, out _).ShouldBeFalse();
    }
}
