using System.Text.Json.Serialization;

namespace Atril.Core.Protocol;

public sealed record HelloResponse(int Protocol, int MinProtocol, HostInfo Host, PairingInfo Pairing);

public sealed record PairingInfo(PairingMethod Method);

[JsonConverter(typeof(JsonStringEnumConverter<PairingMethod>))]
public enum PairingMethod
{
    [JsonStringEnumMemberName("code")]
    Code,
}
