using System.Text.Json.Serialization;

namespace Atril.Core.Protocol;

public sealed record ProblemResponse(
    string Type,
    string Title,
    int Status,
    [property: JsonIgnore(Condition = JsonIgnoreCondition.WhenWritingNull)] string? Detail = null,
    [property: JsonIgnore(Condition = JsonIgnoreCondition.WhenWritingNull)] string? Instance = null,
    [property: JsonIgnore(Condition = JsonIgnoreCondition.WhenWritingNull)] int? RetryAfterSeconds = null);

public static class ProblemTypes
{
    public const string BadRequest = "urn:atril:problem:bad-request";
    public const string InvalidCode = "urn:atril:problem:invalid-code";
    public const string TooManyAttempts = "urn:atril:problem:too-many-attempts";
    public const string Unauthorized = "urn:atril:problem:unauthorized";
    public const string ForbiddenNetwork = "urn:atril:problem:forbidden-network";
    public const string ForbiddenOrigin = "urn:atril:problem:forbidden-origin";
    public const string IncompatibleProtocol = "urn:atril:problem:incompatible-protocol";
    public const string NotFound = "urn:atril:problem:not-found";
    public const string Internal = "urn:atril:problem:internal";
}
