using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.Json.Serialization.Metadata;
using Atril.Core.Protocol;

namespace Atril.Core.Tests.Protocol;

public sealed class ContractTests
{
    private static readonly string FixturesDirectory = Path.Combine(AppContext.BaseDirectory, "fixtures");

    public static TheoryData<string> Fixtures()
    {
        var data = new TheoryData<string>();
        foreach (var file in Directory.EnumerateFiles(FixturesDirectory, "*.json").Order(StringComparer.Ordinal))
        {
            data.Add(Path.GetFileName(file));
        }

        return data;
    }

    [Theory]
    [MemberData(nameof(Fixtures))]
    public void FixtureRoundTripsUnchanged(string fixture)
    {
        var json = File.ReadAllText(Path.Combine(FixturesDirectory, fixture));
        var typeInfo = TypeInfoFor(fixture);

        var model = JsonSerializer.Deserialize(json, typeInfo);
        var serialized = JsonSerializer.Serialize(model, typeInfo);

        JsonNode.DeepEquals(JsonNode.Parse(json), JsonNode.Parse(serialized)).ShouldBeTrue(serialized);
    }

    [Fact]
    public void EveryContractTypeHasAtLeastOneFixture()
    {
        var names = Directory.EnumerateFiles(FixturesDirectory, "*.json").Select(Path.GetFileName).ToArray();

        names.ShouldContain("hello.json");
        names.ShouldContain("pair-request.json");
        names.ShouldContain("pair-response.json");
        names.ShouldContain(name => name!.StartsWith("problem-", StringComparison.Ordinal));
        names.ShouldContain(name => name!.StartsWith("state-", StringComparison.Ordinal));
    }

    [Fact]
    public void DatesAreWrittenInUtcWithMilliseconds()
    {
        var health = new HealthResponse("ok", new DateTimeOffset(2026, 11, 29, 15, 30, 12, 5, TimeSpan.FromHours(-3)));

        var json = JsonSerializer.Serialize(health, AtrilJsonContext.Default.HealthResponse);

        json.ShouldBe("""{"status":"ok","hostTime":"2026-11-29T18:30:12.005Z"}""");
    }

    [Fact]
    public void NullsAreWrittenInSnapshots()
    {
        var snapshot = new StateSnapshot(
            ProtocolVersion.Current,
            1,
            DateTimeOffset.UnixEpoch,
            new HostInfo("h_3c9e1f0a7b2d4e68", "Notebook", "0.1.0"),
            PowerPointStatus.NotRunning,
            null,
            null);

        var node = JsonNode.Parse(JsonSerializer.Serialize(snapshot, AtrilJsonContext.Default.StateSnapshot))!.AsObject();

        node.ContainsKey("presentation").ShouldBeTrue();
        node["presentation"].ShouldBeNull();
        node["powerPoint"]!.GetValue<string>().ShouldBe("notRunning");
    }

    private static JsonTypeInfo TypeInfoFor(string fixture) => fixture switch
    {
        "hello.json" => AtrilJsonContext.Default.HelloResponse,
        _ when fixture.StartsWith("pair-request", StringComparison.Ordinal) => AtrilJsonContext.Default.PairRequest,
        "pair-response.json" => AtrilJsonContext.Default.PairResponse,
        _ when fixture.StartsWith("problem-", StringComparison.Ordinal) => AtrilJsonContext.Default.ProblemResponse,
        _ when fixture.StartsWith("state-", StringComparison.Ordinal) => AtrilJsonContext.Default.StateSnapshot,
        _ => throw new InvalidOperationException($"Fixture without a contract type: {fixture}"),
    };
}
