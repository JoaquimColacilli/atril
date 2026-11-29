using Atril.App.Platform;
using Atril.Core.Storage;
using Atril.PowerPoint.SelfTest;
using Microsoft.Extensions.Logging;

namespace Atril.App;

internal static class SelfTestMode
{
    public static int Run(Serilog.ILogger serilog)
    {
        using var loggers = AppLogging.Factory(serilog);
        var report = PowerPointSelfTest.Run(new SelfTestOptions(SingleInstance.IsRunning()), new DialogUser(), new ScreenGrabber(loggers.CreateLogger<ScreenGrabber>()), loggers.CreateLogger("Atril.SelfTest"));
        var path = AppPaths.Timestamped("selftest");
        Directory.CreateDirectory(AppPaths.Logs);
        File.WriteAllText(path, report.ToText(HostVersion.Of(typeof(SelfTestMode).Assembly)));

        var message = report.ExitCode switch
        {
            SelfTestReport.NotInstalled => Text.SelfTestNotInstalled,
            SelfTestReport.PresentationsOpen => Text.SelfTestPresentationsOpen,
            SelfTestReport.AtrilRunning => Text.SelfTestAtrilRunning,
            SelfTestReport.AllPassed => Text.SelfTestPassed(path),
            _ => Text.SelfTestFailed(path),
        };
        MessageBox.Show(message, Text.SelfTestTitle, MessageBoxButtons.OK, report.ExitCode == SelfTestReport.AllPassed ? MessageBoxIcon.Information : MessageBoxIcon.Warning);
        return report.ExitCode;
    }

    private sealed class DialogUser : ISelfTestUser
    {
        public void AskToClosePowerPoint() =>
            MessageBox.Show(Text.SelfTestClosePowerPoint, Text.SelfTestTitle, MessageBoxButtons.OK, MessageBoxIcon.Information);
    }
}
