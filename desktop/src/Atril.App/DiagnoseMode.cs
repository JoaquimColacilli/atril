using Atril.App.Platform;
using Atril.Core.Storage;

namespace Atril.App;

internal static class DiagnoseMode
{
    public static int Run()
    {
        var settings = HostSettingsStore.LoadOrCreate(AppPaths.Settings, () => HostSettings.CreateDefault(Environment.MachineName));
        var report = DiagnosticReport.BuildAsync(settings, snapshot: null, powerPoint: null, listening: SingleInstance.IsRunning(), discovery: null).GetAwaiter().GetResult();
        var path = AppPaths.Timestamped("diagnose");
        Directory.CreateDirectory(AppPaths.Logs);
        File.WriteAllText(path, report);
        MessageBox.Show(Text.DiagnoseSaved(path), Text.AppName, MessageBoxButtons.OK, MessageBoxIcon.Information);
        return 0;
    }
}
