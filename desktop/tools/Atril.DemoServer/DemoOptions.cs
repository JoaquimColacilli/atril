using System.Globalization;

namespace Atril.DemoServer;

internal sealed record DemoOptions(string? PairingCode, TimeSpan? AutoAdvance, int Port, string? Name, string? DataDirectory, string? Web, string? Demo)
{
    public static DemoOptions Parse(string[] args)
    {
        string? code = null;
        TimeSpan? autoAdvance = null;
        var port = 47900;
        string? name = null;
        string? dataDirectory = null;
        string? web = null;
        string? demo = null;

        for (var i = 0; i < args.Length; i++)
        {
            var value = i + 1 < args.Length ? args[i + 1] : null;
            switch (args[i])
            {
                case "--pairing-code" when value is { Length: 6 } && value.All(char.IsAsciiDigit):
                    code = value;
                    i++;
                    break;
                case "--auto-advance" when value is not null:
                    autoAdvance = ParseDuration(value);
                    i++;
                    break;
                case "--port" when int.TryParse(value, NumberStyles.None, CultureInfo.InvariantCulture, out var parsed) && parsed is > 0 and < 65536:
                    port = parsed;
                    i++;
                    break;
                case "--name" when !string.IsNullOrWhiteSpace(value):
                    name = value;
                    i++;
                    break;
                case "--data-dir" when !string.IsNullOrWhiteSpace(value):
                    dataDirectory = value;
                    i++;
                    break;
                case "--web" when !string.IsNullOrWhiteSpace(value):
                    web = value;
                    i++;
                    break;
                case "--demo" when !string.IsNullOrWhiteSpace(value):
                    demo = value;
                    i++;
                    break;
                default:
                    throw new ArgumentException($"Unknown or invalid argument: {args[i]}");
            }
        }

        return new DemoOptions(code, autoAdvance, port, name, dataDirectory, web, demo);
    }

    private static TimeSpan ParseDuration(string text)
    {
        if (text.EndsWith("ms", StringComparison.Ordinal) && int.TryParse(text[..^2], NumberStyles.None, CultureInfo.InvariantCulture, out var milliseconds))
        {
            return TimeSpan.FromMilliseconds(milliseconds);
        }

        if (text.EndsWith('s') && double.TryParse(text[..^1], NumberStyles.AllowDecimalPoint, CultureInfo.InvariantCulture, out var seconds))
        {
            return TimeSpan.FromSeconds(seconds);
        }

        throw new ArgumentException($"Invalid duration: {text}");
    }
}
