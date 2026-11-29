using System.Reflection;
using System.Text.Json;
using System.Text.Json.Serialization;
using Atril.Core.Identity;

namespace Atril.Core.Storage;

public sealed record HostSettings(string HostId, string Name, int Port, int ExportWidth, bool AutoStart, bool FirstRunDone)
{
    public const int DefaultPort = 47900;
    public const int DefaultExportWidth = 1600;
    public const int MaxNameLength = 63;

    public static HostSettings CreateDefault(string name) =>
        new(Identity.HostId.Create(), Trim(name), DefaultPort, DefaultExportWidth, AutoStart: true, FirstRunDone: false);

    public static string Trim(string name)
    {
        ArgumentNullException.ThrowIfNull(name);
        var trimmed = name.Trim();
        return trimmed.Length <= MaxNameLength ? trimmed : trimmed[..MaxNameLength];
    }
}

public static class HostSettingsStore
{
    public static HostSettings LoadOrCreate(string path, Func<HostSettings> create)
    {
        ArgumentNullException.ThrowIfNull(path);
        ArgumentNullException.ThrowIfNull(create);
        if (File.Exists(path))
        {
            try
            {
                var loaded = JsonSerializer.Deserialize(File.ReadAllText(path), SettingsJsonContext.Default.HostSettings);
                if (loaded is not null)
                {
                    return loaded;
                }
            }
            catch (JsonException)
            {
                File.Move(path, path + ".bad", overwrite: true);
            }
        }

        var created = create();
        Save(path, created);
        return created;
    }

    public static void Save(string path, HostSettings settings) =>
        AtomicFile.WriteAllText(path, JsonSerializer.Serialize(settings, SettingsJsonContext.Default.HostSettings));
}

public static class HostVersion
{
    public static string Of(Assembly assembly)
    {
        ArgumentNullException.ThrowIfNull(assembly);
        var informational = assembly.GetCustomAttribute<AssemblyInformationalVersionAttribute>()?.InformationalVersion;
        if (!string.IsNullOrEmpty(informational))
        {
            var plus = informational.IndexOf('+', StringComparison.Ordinal);
            return plus < 0 ? informational : informational[..plus];
        }

        var version = assembly.GetName().Version ?? new Version(0, 0, 0);
        return $"{version.Major}.{version.Minor}.{Math.Max(0, version.Build)}";
    }
}

[JsonSourceGenerationOptions(PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase, WriteIndented = true)]
[JsonSerializable(typeof(HostSettings))]
public sealed partial class SettingsJsonContext : JsonSerializerContext;
