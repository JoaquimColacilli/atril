using System.Text.Json.Serialization;

namespace Atril.Core.Protocol;

[JsonSourceGenerationOptions(
    PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase,
    DefaultIgnoreCondition = JsonIgnoreCondition.Never,
    RespectNullableAnnotations = true,
    RespectRequiredConstructorParameters = true,
    Converters = [typeof(UtcMillisecondsConverter)])]
[JsonSerializable(typeof(HelloResponse))]
[JsonSerializable(typeof(PairRequest))]
[JsonSerializable(typeof(PairResponse))]
[JsonSerializable(typeof(ProblemResponse))]
[JsonSerializable(typeof(StateSnapshot))]
[JsonSerializable(typeof(HealthResponse))]
public sealed partial class AtrilJsonContext : JsonSerializerContext;
