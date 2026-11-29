namespace Atril.App;

internal static class AppPaths
{
    public static string Data { get; } = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "AtrilData");

    public static string Settings => Path.Combine(Data, "settings.json");

    public static string Devices => Path.Combine(Data, "devices.json");

    public static string Slides => Path.Combine(Data, "cache", "slides");

    public static string Logs => Path.Combine(Data, "logs");

    public static string Timestamped(string prefix) =>
        Path.Combine(Logs, $"{prefix}-{DateTime.Now:yyyyMMdd-HHmmss}.txt");
}
