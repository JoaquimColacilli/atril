namespace Atril.Core.Protocol;

public sealed record HealthResponse(string Status, DateTimeOffset HostTime);
