using System.Globalization;
using System.Resources;

namespace Atril.App;

internal static class Text
{
    private static readonly ResourceManager Resources = new("Atril.App.Strings", typeof(Text).Assembly);

    public static string AppName => Get(nameof(AppName));

    public static string TrayExit => Get(nameof(TrayExit));

    public static string TrayWaitingPowerPoint => Get(nameof(TrayWaitingPowerPoint));

    public static string SelfTestTitle => Get(nameof(SelfTestTitle));

    public static string SelfTestNotInstalled => Get(nameof(SelfTestNotInstalled));

    public static string SelfTestPresentationsOpen => Get(nameof(SelfTestPresentationsOpen));

    public static string SelfTestAtrilRunning => Get(nameof(SelfTestAtrilRunning));

    public static string SelfTestClosePowerPoint => Get(nameof(SelfTestClosePowerPoint));

    public static string SelfTestPassed(string path) => Format(nameof(SelfTestPassed), path);

    public static string SelfTestFailed(string path) => Format(nameof(SelfTestFailed), path);

    public static string Get(string name) =>
        Resources.GetString(name, CultureInfo.CurrentUICulture) ?? throw new InvalidOperationException($"Missing string resource {name}.");

    public static string Format(string name, params object[] values) =>
        string.Format(CultureInfo.CurrentCulture, Get(name), values);
}
