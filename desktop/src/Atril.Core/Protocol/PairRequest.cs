using System.Text.Json.Serialization;

namespace Atril.Core.Protocol;

public sealed record PairRequest(string Code, DeviceInfo Device);

public sealed record DeviceInfo(string Id, string Name, DevicePlatform Platform, string AppVersion);

[JsonConverter(typeof(JsonStringEnumConverter<DevicePlatform>))]
public enum DevicePlatform
{
    [JsonStringEnumMemberName("android")]
    Android,

    [JsonStringEnumMemberName("web")]
    Web,
}
