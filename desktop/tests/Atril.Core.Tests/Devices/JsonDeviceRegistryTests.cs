using Atril.Core.Devices;
using Atril.Core.Protocol;
using Atril.Core.Security;
using Microsoft.Extensions.Time.Testing;

namespace Atril.Core.Tests.Devices;

public sealed class JsonDeviceRegistryTests : IDisposable
{
    private static readonly DeviceInfo Phone = new("9b2f7c1e-4a3d-4e8b-9f10-2c6d5e7a8b90", "Galaxy S25 Ultra", DevicePlatform.Android, "0.1.0");

    private readonly FakeTimeProvider _time = new(new DateTimeOffset(2026, 11, 29, 18, 0, 0, TimeSpan.Zero));
    private readonly string _directory = Directory.CreateTempSubdirectory("atril-devices-").FullName;

    private string FilePath => Path.Combine(_directory, "devices.json");

    [Fact]
    public void PairedDeviceIsFoundByItsToken()
    {
        var registry = new JsonDeviceRegistry(FilePath, _time);
        var token = AccessToken.Create();

        registry.Pair(Phone, token);

        registry.FindByToken(token)!.Id.ShouldBe(Phone.Id);
        registry.FindByToken(AccessToken.Create()).ShouldBeNull();
    }

    [Fact]
    public void PairingTheSameDeviceAgainReplacesItsToken()
    {
        var registry = new JsonDeviceRegistry(FilePath, _time);
        var first = AccessToken.Create();
        var second = AccessToken.Create();

        registry.Pair(Phone, first);
        registry.Pair(Phone with { Name = "Celular de Joaco" }, second);

        registry.FindByToken(first).ShouldBeNull();
        registry.FindByToken(second)!.Name.ShouldBe("Celular de Joaco");
        registry.All.Count.ShouldBe(1);
    }

    [Fact]
    public void RemovedDeviceIsNotFoundAndRaisesRemoved()
    {
        var registry = new JsonDeviceRegistry(FilePath, _time);
        var token = AccessToken.Create();
        var removed = new List<string>();
        registry.Removed += removed.Add;
        registry.Pair(Phone, token);

        registry.Remove(Phone.Id).ShouldBeTrue();

        registry.FindByToken(token).ShouldBeNull();
        removed.ShouldBe([Phone.Id]);
    }

    [Fact]
    public void DevicesSurviveARestart()
    {
        var token = AccessToken.Create();
        new JsonDeviceRegistry(FilePath, _time).Pair(Phone, token);

        var reloaded = new JsonDeviceRegistry(FilePath, _time);

        reloaded.FindByToken(token)!.PairedAt.ShouldBe(_time.GetUtcNow());
        File.ReadAllText(FilePath).ShouldNotContain(token);
    }

    [Fact]
    public void LastSeenIsWrittenToDiskAtMostOncePerMinute()
    {
        var registry = new JsonDeviceRegistry(FilePath, _time);
        var token = AccessToken.Create();
        registry.Pair(Phone, token);
        var pairedAt = _time.GetUtcNow();

        _time.Advance(TimeSpan.FromSeconds(30));
        registry.Touch(Phone.Id);
        new JsonDeviceRegistry(FilePath, _time).FindByToken(token)!.LastSeen.ShouldBe(pairedAt);

        _time.Advance(TimeSpan.FromSeconds(31));
        registry.Touch(Phone.Id);
        new JsonDeviceRegistry(FilePath, _time).FindByToken(token)!.LastSeen.ShouldBe(_time.GetUtcNow());
    }

    [Fact]
    public void CorruptFileIsMovedAsideAndTheRegistryStartsEmpty()
    {
        File.WriteAllText(FilePath, "{ not json");

        var registry = new JsonDeviceRegistry(FilePath, _time);

        registry.All.ShouldBeEmpty();
        File.Exists(FilePath + ".bad").ShouldBeTrue();
    }

    public void Dispose() => Directory.Delete(_directory, recursive: true);
}
