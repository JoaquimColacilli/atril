using System.Diagnostics.CodeAnalysis;
using Atril.Core.Identity;

namespace Atril.Core.Live;

public sealed record LiveCapture(string Id, ReadOnlyMemory<byte> Bytes, string ContentType)
{
    public string Path => LiveCaptures.PathFor(Id);
}

public sealed class LiveCaptures
{
    public const int Kept = 10;
    public const string Jpeg = "image/jpeg";
    public const string Png = "image/png";

    private readonly Lock _gate = new();
    private readonly Queue<LiveCapture> _captures = new();

    public LiveCapture Add(byte[] bytes, string contentType)
    {
        ArgumentNullException.ThrowIfNull(bytes);
        ArgumentNullException.ThrowIfNull(contentType);
        var capture = new LiveCapture(CaptureId.Create(), bytes, contentType);
        lock (_gate)
        {
            _captures.Enqueue(capture);
            while (_captures.Count > Kept)
            {
                _captures.Dequeue();
            }
        }

        return capture;
    }

    public bool TryGet(string id, [NotNullWhen(true)] out LiveCapture? capture)
    {
        lock (_gate)
        {
            capture = _captures.FirstOrDefault(candidate => string.Equals(candidate.Id, id, StringComparison.Ordinal));
        }

        return capture is not null;
    }

    public static string PathFor(string id) => $"/v1/live/{id}.jpg";
}
