using System.Collections.Concurrent;
using System.Security.Cryptography;
using Microsoft.Net.Http.Headers;

namespace Atril.Server.Images;

internal sealed class SlideImageTags
{
    private readonly ConcurrentDictionary<string, CachedTag> _tags = new(StringComparer.OrdinalIgnoreCase);

    public EntityTagHeaderValue For(string path)
    {
        var file = new FileInfo(path);
        var length = file.Length;
        var ticks = file.LastWriteTimeUtc.Ticks;
        if (_tags.TryGetValue(path, out var cached) && cached.Length == length && cached.Ticks == ticks)
        {
            return cached.Tag;
        }

        using var stream = File.OpenRead(path);
        var hash = SHA256.HashData(stream);
        var tag = new EntityTagHeaderValue("\"" + Convert.ToHexStringLower(hash.AsSpan(0, 16)) + "\"");
        _tags[path] = new CachedTag(length, ticks, tag);
        return tag;
    }

    private sealed record CachedTag(long Length, long Ticks, EntityTagHeaderValue Tag);
}
