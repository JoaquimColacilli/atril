using System.Text.Json;
using System.Text.Json.Serialization;
using Atril.Core.Protocol;
using Atril.Core.Security;
using Atril.Core.Storage;

namespace Atril.Core.Devices;

public sealed record PairedDevice(
    string Id,
    string Name,
    DevicePlatform Platform,
    string AppVersion,
    string TokenHash,
    DateTimeOffset PairedAt,
    DateTimeOffset LastSeen);

public interface IDeviceRegistry
{
    event Action<string>? Removed;

    IReadOnlyList<PairedDevice> All { get; }

    PairedDevice Pair(DeviceInfo device, string token);

    PairedDevice? FindByToken(string token);

    void Touch(string deviceId);

    bool Remove(string deviceId);
}

public sealed class JsonDeviceRegistry : IDeviceRegistry
{
    private static readonly TimeSpan LastSeenWriteInterval = TimeSpan.FromMinutes(1);
    private static readonly TimeSpan LoadRetryDelay = TimeSpan.FromMilliseconds(200);
    private const int LoadAttempts = 3;

    private readonly string _path;
    private readonly TimeProvider _time;
    private readonly Lock _gate = new();
    private readonly Dictionary<string, DateTimeOffset> _persistedLastSeen = new(StringComparer.Ordinal);
    private readonly List<PairedDevice> _devices;
    private bool _readOnly;

    public JsonDeviceRegistry(string path, TimeProvider time)
    {
        ArgumentNullException.ThrowIfNull(path);
        ArgumentNullException.ThrowIfNull(time);
        _path = path;
        _time = time;
        _devices = Load();
        RememberPersisted();
    }

    public event Action<string>? Removed;

    public IReadOnlyList<PairedDevice> All
    {
        get
        {
            lock (_gate)
            {
                return [.. _devices];
            }
        }
    }

    public PairedDevice Pair(DeviceInfo device, string token)
    {
        ArgumentNullException.ThrowIfNull(device);
        var now = _time.GetUtcNow();
        var paired = new PairedDevice(device.Id, device.Name, device.Platform, device.AppVersion, AccessToken.Hash(token), now, now);
        lock (_gate)
        {
            _devices.RemoveAll(existing => existing.Id == device.Id);
            _devices.Add(paired);
            Save();
        }

        return paired;
    }

    public PairedDevice? FindByToken(string token)
    {
        if (!AccessToken.IsWellFormed(token))
        {
            return null;
        }

        lock (_gate)
        {
            return _devices.FirstOrDefault(device => AccessToken.Matches(token, device.TokenHash));
        }
    }

    public void Touch(string deviceId)
    {
        var now = _time.GetUtcNow();
        lock (_gate)
        {
            var index = _devices.FindIndex(device => device.Id == deviceId);
            if (index < 0)
            {
                return;
            }

            _devices[index] = _devices[index] with { LastSeen = now };
            if (!_persistedLastSeen.TryGetValue(deviceId, out var persisted) || now - persisted >= LastSeenWriteInterval)
            {
                try
                {
                    Save();
                }
                catch (IOException)
                {
                    _persistedLastSeen[deviceId] = now;
                }
                catch (UnauthorizedAccessException)
                {
                    _persistedLastSeen[deviceId] = now;
                }
            }
        }
    }

    public bool Remove(string deviceId)
    {
        bool removed;
        lock (_gate)
        {
            removed = _devices.RemoveAll(device => device.Id == deviceId) > 0;
            if (removed)
            {
                Save();
            }
        }

        if (removed)
        {
            Removed?.Invoke(deviceId);
        }

        return removed;
    }

    private List<PairedDevice> Load()
    {
        if (!File.Exists(_path))
        {
            return [];
        }

        for (var attempt = 1; ; attempt++)
        {
            try
            {
                var file = JsonSerializer.Deserialize(File.ReadAllText(_path), StorageJsonContext.Default.DeviceFile);
                return file?.Devices.ToList() ?? [];
            }
            catch (JsonException)
            {
                File.Move(_path, _path + ".bad", overwrite: true);
                return [];
            }
            catch (IOException) when (attempt < LoadAttempts)
            {
                Thread.Sleep(LoadRetryDelay);
            }
            catch (IOException)
            {
                _readOnly = true;
                return [];
            }
        }
    }

    private void Save()
    {
        if (_readOnly)
        {
            return;
        }

        AtomicFile.WriteAllText(_path, JsonSerializer.Serialize(new DeviceFile(1, [.. _devices]), StorageJsonContext.Default.DeviceFile));
        RememberPersisted();
    }

    private void RememberPersisted()
    {
        _persistedLastSeen.Clear();
        foreach (var device in _devices)
        {
            _persistedLastSeen[device.Id] = device.LastSeen;
        }
    }
}

public sealed record DeviceFile(int Version, IReadOnlyList<PairedDevice> Devices);

[JsonSourceGenerationOptions(
    PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase,
    WriteIndented = true,
    RespectNullableAnnotations = true)]
[JsonSerializable(typeof(DeviceFile))]
public sealed partial class StorageJsonContext : JsonSerializerContext;
