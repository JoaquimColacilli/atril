using System.Globalization;
using System.Security.Cryptography;
using System.Text;

namespace Atril.Core.Identity;

public sealed record PresentationFingerprint(
    string PathOrName,
    IReadOnlyList<int> SlideIds,
    DateTimeOffset? LastWriteUtc,
    long? Size,
    int Regeneration);

public static class HostId
{
    public static string Create() => "h_" + Convert.ToHexStringLower(RandomNumberGenerator.GetBytes(8));
}

public static class CaptureId
{
    public static string Create() => "c_" + Convert.ToHexStringLower(RandomNumberGenerator.GetBytes(8));
}

public static class PresentationId
{
    public static string Compute(PresentationFingerprint fingerprint)
    {
        ArgumentNullException.ThrowIfNull(fingerprint);
        var canonical = string.Join(
            '\n',
            fingerprint.PathOrName,
            string.Join(',', fingerprint.SlideIds.Select(id => id.ToString(CultureInfo.InvariantCulture))),
            fingerprint.LastWriteUtc?.UtcTicks.ToString(CultureInfo.InvariantCulture) ?? "-",
            fingerprint.Size?.ToString(CultureInfo.InvariantCulture) ?? "-",
            fingerprint.Regeneration.ToString(CultureInfo.InvariantCulture));

        var hash = SHA256.HashData(Encoding.UTF8.GetBytes(canonical));
        return "p_" + Convert.ToHexStringLower(hash.AsSpan(0, 8));
    }
}
