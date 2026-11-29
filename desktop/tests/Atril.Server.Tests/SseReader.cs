using System.Text;

namespace Atril.Server.Tests;

public sealed record SseFrame(IReadOnlyDictionary<string, string> Fields)
{
    public string? Event => Fields.GetValueOrDefault("event");

    public string? Data => Fields.GetValueOrDefault("data");

    public string? Id => Fields.GetValueOrDefault("id");

    public string? Retry => Fields.GetValueOrDefault("retry");
}

public sealed class SseReader(Stream stream) : IDisposable
{
    private readonly StreamReader _reader = new(stream, Encoding.UTF8);

    public async Task<SseFrame?> NextAsync(CancellationToken cancellationToken)
    {
        var fields = new Dictionary<string, string>(StringComparer.Ordinal);
        while (true)
        {
            var line = await _reader.ReadLineAsync(cancellationToken);
            if (line is null)
            {
                return null;
            }

            if (line.Length == 0)
            {
                if (fields.Count > 0)
                {
                    return new SseFrame(fields);
                }

                continue;
            }

            var separator = line.IndexOf(':', StringComparison.Ordinal);
            var key = separator < 0 ? line : line[..separator];
            var value = separator < 0 ? string.Empty : line[(separator + 1)..].TrimStart(' ');
            fields[key] = value;
        }
    }

    public void Dispose() => _reader.Dispose();
}
