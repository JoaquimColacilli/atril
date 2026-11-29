namespace Atril.App;

internal sealed record LaunchOptions(bool Demo, bool SelfTest, bool Diagnose, bool Minimized)
{
    public static LaunchOptions Parse(IReadOnlyCollection<string> args)
    {
        ArgumentNullException.ThrowIfNull(args);
        return new LaunchOptions(
            args.Contains("--demo", StringComparer.OrdinalIgnoreCase),
            args.Contains("--self-test", StringComparer.OrdinalIgnoreCase),
            args.Contains("--diagnose", StringComparer.OrdinalIgnoreCase),
            args.Contains("--minimized", StringComparer.OrdinalIgnoreCase));
    }
}
